//! JaQScanner zero-dependency Rust/WASM document scanning & filter engine.
//! Exports raw C ABI functions for minimal binary size and instant Safari boot.

use std::alloc::{alloc as std_alloc, dealloc as std_dealloc, Layout};
use std::slice;

#[no_mangle]
pub extern "C" fn alloc(len: usize) -> *mut u8 {
    if len == 0 {
        return std::ptr::null_mut();
    }
    let layout = Layout::from_size_align(len, 4).unwrap();
    unsafe { std_alloc(layout) }
}

#[no_mangle]
pub extern "C" fn dealloc(ptr: *mut u8, len: usize) {
    if ptr.is_null() || len == 0 {
        return;
    }
    let layout = Layout::from_size_align(len, 4).unwrap();
    unsafe { std_dealloc(ptr, layout) }
}

#[inline]
fn clamp_u8(v: f32) -> u8 {
    if v <= 0.0 {
        0
    } else if v >= 255.0 {
        255
    } else {
        v as u8
    }
}

#[inline]
fn luma(r: u8, g: u8, b: u8) -> f32 {
    0.299 * r as f32 + 0.587 * g as f32 + 0.114 * b as f32
}

/// Detects likely document quad corners and writes 8 normalized floats
/// [tlx, tly, trx, try, brx, bry, blx, bly] into `out_ptr`.
#[no_mangle]
pub extern "C" fn detect_edges(
    rgba_ptr: *const u8,
    width: usize,
    height: usize,
    out_ptr: *mut f32,
) {
    let out = unsafe { slice::from_raw_parts_mut(out_ptr, 8) };
    let fallback = [0.08f32, 0.08, 0.92, 0.08, 0.92, 0.92, 0.08, 0.92];
    if width < 16 || height < 16 || rgba_ptr.is_null() {
        out.copy_from_slice(&fallback);
        return;
    }

    let rgba = unsafe { slice::from_raw_parts(rgba_ptr, width * height * 4) };
    let max_dim = 220usize;
    let scale = (width.max(height) as f32 / max_dim as f32).max(1.0);
    let sw = ((width as f32 / scale).round() as usize).max(24);
    let sh = ((height as f32 / scale).round() as usize).max(24);

    // Downscale to grayscale luminance
    let mut gray = vec![0.0f32; sw * sh];
    for y in 0..sh {
        let sy = ((y as f32 + 0.5) * height as f32 / sh as f32) as usize;
        let sy = sy.min(height - 1);
        for x in 0..sw {
            let sx = ((x as f32 + 0.5) * width as f32 / sw as f32) as usize;
            let sx = sx.min(width - 1);
            let idx = (sy * width + sx) * 4;
            gray[y * sw + x] = luma(rgba[idx], rgba[idx + 1], rgba[idx + 2]);
        }
    }

    // 3x3 box blur to suppress paper grain and desk texture
    let mut blur = vec![0.0f32; sw * sh];
    for y in 1..sh - 1 {
        for x in 1..sw - 1 {
            let mut sum = 0.0f32;
            for ky in -1isize..=1 {
                let row = (y as isize + ky) as usize * sw;
                for kx in -1isize..=1 {
                    sum += gray[row + (x as isize + kx) as usize];
                }
            }
            blur[y * sw + x] = sum / 9.0;
        }
    }

    // Sobel gradient magnitude
    let mut mag = vec![0.0f32; sw * sh];
    let mut max_mag = 0.0f32;
    let mut hist = [0u32; 256];
    for y in 2..sh - 2 {
        for x in 2..sw - 2 {
            let p = |dx: isize, dy: isize| -> f32 {
                blur[(y as isize + dy) as usize * sw + (x as isize + dx) as usize]
            };
            let gx = -p(-1, -1) + p(1, -1) - 2.0 * p(-1, 0) + 2.0 * p(1, 0) - p(-1, 1) + p(1, 1);
            let gy = -p(-1, -1) - 2.0 * p(0, -1) - p(1, -1) + p(-1, 1) + 2.0 * p(0, 1) + p(1, 1);
            let m = (gx * gx + gy * gy).sqrt();
            mag[y * sw + x] = m;
            if m > max_mag {
                max_mag = m;
            }
            let bin = ((m * 0.5).min(255.0)) as usize;
            hist[bin] += 1;
        }
    }

    if max_mag < 20.0 {
        out.copy_from_slice(&fallback);
        return;
    }

    // Adaptive 92nd percentile threshold for strong outer document borders
    let total_inner = ((sw - 4) * (sh - 4)) as u32;
    let target = (total_inner as f32 * 0.92) as u32;
    let mut acc = 0u32;
    let mut thresh = 45.0f32;
    for (bin, count) in hist.iter().enumerate() {
        acc += count;
        if acc >= target {
            thresh = (bin as f32 * 2.0).max(28.0);
            break;
        }
    }

    // Score extremal corners on bright-to-dark page boundary
    let mut tl = (sw as f32, sh as f32, f32::MAX);
    let mut tr = (0.0f32, sh as f32, f32::MIN);
    let mut br = (0.0f32, 0.0f32, f32::MIN);
    let mut bl = (sw as f32, 0.0f32, f32::MAX);
    let mut edge_count = 0usize;

    for y in 3..sh - 3 {
        for x in 3..sw - 3 {
            let m = mag[y * sw + x];
            if m < thresh {
                continue;
            }
            // Prefer edges that touch bright paper pixels inside a 3x3 neighborhood
            let local_max_luma = gray[y * sw + x]
                .max(gray[y * sw + x - 2])
                .max(gray[y * sw + x + 2])
                .max(gray[(y - 2) * sw + x])
                .max(gray[(y + 2) * sw + x]);
            if local_max_luma < 95.0 {
                continue;
            }
            edge_count += 1;
            let fx = x as f32;
            let fy = y as f32;
            let s = fx + fy;
            let d = fx - fy;
            if s < tl.2 {
                tl = (fx, fy, s);
            }
            if d > tr.2 {
                tr = (fx, fy, d);
            }
            if s > br.2 {
                br = (fx, fy, s);
            }
            if d < bl.2 {
                bl = (fx, fy, d);
            }
        }
    }

    if edge_count < 30 {
        out.copy_from_slice(&fallback);
        return;
    }

    let pts = [
        (tl.0 / sw as f32, tl.1 / sh as f32),
        (tr.0 / sw as f32, tr.1 / sh as f32),
        (br.0 / sw as f32, br.1 / sh as f32),
        (bl.0 / sw as f32, bl.1 / sh as f32),
    ];

    // Validate quad area via shoelace formula
    let mut area = 0.0f32;
    for i in 0..4 {
        let (x1, y1) = pts[i];
        let (x2, y2) = pts[(i + 1) % 4];
        area += x1 * y2 - x2 * y1;
    }
    let area = area.abs() * 0.5;
    if !(0.12..=0.97).contains(&area) {
        out.copy_from_slice(&fallback);
        return;
    }

    out[0] = pts[0].0.clamp(0.01, 0.99);
    out[1] = pts[0].1.clamp(0.01, 0.99);
    out[2] = pts[1].0.clamp(0.01, 0.99);
    out[3] = pts[1].1.clamp(0.01, 0.99);
    out[4] = pts[2].0.clamp(0.01, 0.99);
    out[5] = pts[2].1.clamp(0.01, 0.99);
    out[6] = pts[3].0.clamp(0.01, 0.99);
    out[7] = pts[3].1.clamp(0.01, 0.99);
}

/// Solves 8x8 linear system Ax = b via Gaussian elimination with partial pivoting.
fn solve_8x8(mut a: [[f64; 9]; 8]) -> Option<[f64; 8]> {
    for col in 0..8 {
        let mut pivot = col;
        let mut max_val = a[col][col].abs();
        for row in (col + 1)..8 {
            let v = a[row][col].abs();
            if v > max_val {
                max_val = v;
                pivot = row;
            }
        }
        if max_val < 1e-12 {
            return None;
        }
        if pivot != col {
            a.swap(col, pivot);
        }
        let div = a[col][col];
        for k in col..9 {
            a[col][k] /= div;
        }
        for row in 0..8 {
            if row == col {
                continue;
            }
            let factor = a[row][col];
            for k in col..9 {
                a[row][k] -= factor * a[col][k];
            }
        }
    }
    let mut x = [0.0f64; 8];
    for i in 0..8 {
        x[i] = a[i][8];
    }
    Some(x)
}

/// Bilinearly warps source quad (normalized TL, TR, BR, BL) into dst rectangle.
#[no_mangle]
pub extern "C" fn warp_perspective(
    src_ptr: *const u8,
    src_w: usize,
    src_h: usize,
    corners_ptr: *const f32,
    dst_ptr: *mut u8,
    dst_w: usize,
    dst_h: usize,
) {
    let src = unsafe { slice::from_raw_parts(src_ptr, src_w * src_h * 4) };
    let dst = unsafe { slice::from_raw_parts_mut(dst_ptr, dst_w * dst_h * 4) };
    let c = unsafe { slice::from_raw_parts(corners_ptr, 8) };

    let dw = (dst_w.max(2) - 1) as f64;
    let dh = (dst_h.max(2) - 1) as f64;
    let sw = (src_w.max(2) - 1) as f64;
    let sh = (src_h.max(2) - 1) as f64;

    let src_pts = [
        (c[0] as f64 * sw, c[1] as f64 * sh),
        (c[2] as f64 * sw, c[3] as f64 * sh),
        (c[4] as f64 * sw, c[5] as f64 * sh),
        (c[6] as f64 * sw, c[7] as f64 * sh),
    ];
    let dst_pts = [(0.0, 0.0), (dw, 0.0), (dw, dh), (0.0, dh)];

    // Map dst -> src
    let mut mat = [[0.0f64; 9]; 8];
    for i in 0..4 {
        let (dx, dy) = dst_pts[i];
        let (sx, sy) = src_pts[i];
        mat[i * 2] = [dx, dy, 1.0, 0.0, 0.0, 0.0, -dx * sx, -dy * sx, sx];
        mat[i * 2 + 1] = [0.0, 0.0, 0.0, dx, dy, 1.0, -dx * sy, -dy * sy, sy];
    }

    let Some(h) = solve_8x8(mat) else {
        return;
    };

    let max_x = (src_w - 1) as f64;
    let max_y = (src_h - 1) as f64;
    for y in 0..dst_h {
        let fy = y as f64;
        let row_out = y * dst_w * 4;
        for x in 0..dst_w {
            let fx = x as f64;
            let denom = h[6] * fx + h[7] * fy + 1.0;
            let sx = ((h[0] * fx + h[1] * fy + h[2]) / denom).clamp(0.0, max_x);
            let sy = ((h[3] * fx + h[4] * fy + h[5]) / denom).clamp(0.0, max_y);

            let x0 = sx as usize;
            let y0 = sy as usize;
            let x1 = (x0 + 1).min(src_w - 1);
            let y1 = (y0 + 1).min(src_h - 1);
            let tx = (sx - x0 as f64) as f32;
            let ty = (sy - y0 as f64) as f32;

            let i00 = (y0 * src_w + x0) * 4;
            let i10 = (y0 * src_w + x1) * 4;
            let i01 = (y1 * src_w + x0) * 4;
            let i11 = (y1 * src_w + x1) * 4;

            let o = row_out + x * 4;
            for ch in 0..3 {
                let top = src[i00 + ch] as f32 * (1.0 - tx) + src[i10 + ch] as f32 * tx;
                let bot = src[i01 + ch] as f32 * (1.0 - tx) + src[i11 + ch] as f32 * tx;
                dst[o + ch] = clamp_u8(top * (1.0 - ty) + bot * ty);
            }
            dst[o + 3] = 255;
        }
    }
}

/// Integral image helper for fast O(1) local window average (shadow removal / B&W).
fn build_integral_luma(rgba: &[u8], w: usize, h: usize) -> Vec<f64> {
    let iw = w + 1;
    let mut integral = vec![0.0f64; iw * (h + 1)];
    for y in 0..h {
        let mut row_sum = 0.0f64;
        for x in 0..w {
            let idx = (y * w + x) * 4;
            row_sum += luma(rgba[idx], rgba[idx + 1], rgba[idx + 2]) as f64;
            integral[(y + 1) * iw + (x + 1)] = integral[y * iw + (x + 1)] + row_sum;
        }
    }
    integral
}

#[inline]
fn box_mean(integral: &[f64], w: usize, h: usize, x: usize, y: usize, r: usize) -> f32 {
    let x0 = x.saturating_sub(r);
    let y0 = y.saturating_sub(r);
    let x1 = (x + r + 1).min(w);
    let y1 = (y + r + 1).min(h);
    let iw = w + 1;
    let sum = integral[y1 * iw + x1] - integral[y0 * iw + x1] - integral[y1 * iw + x0] + integral[y0 * iw + x0];
    let count = ((x1 - x0) * (y1 - y0)) as f64;
    (sum / count) as f32
}

/// Applies document cleanup filter in-place to RGBA buffer.
/// filter_id: 0=Original, 1=Magic Pro, 2=No Shadow, 3=B&W Crisp, 4=Grayscale, 5=High Contrast
/// brightness: -100..100, contrast: -100..100
#[no_mangle]
pub extern "C" fn apply_filter(
    rgba_ptr: *mut u8,
    width: usize,
    height: usize,
    filter_id: i32,
    brightness: i32,
    contrast: i32,
) {
    if rgba_ptr.is_null() || width == 0 || height == 0 {
        return;
    }
    let rgba = unsafe { slice::from_raw_parts_mut(rgba_ptr, width * height * 4) };
    let total = width * height;

    match filter_id {
        // Magic Pro: shadow removal + crisp white paper + ink boost
        1 => {
            let integral = build_integral_luma(rgba, width, height);
            let r = (width.min(height) / 14).clamp(18, 84);
            for y in 0..height {
                for x in 0..width {
                    let i = (y * width + x) * 4;
                    let bg = box_mean(&integral, width, height, x, y, r).max(32.0);
                    let scale = (252.0 / bg).clamp(0.85, 2.35);
                    for ch in 0..3 {
                        let v = rgba[i + ch] as f32 * scale;
                        // S-curve + clean white ceiling
                        let n = (v / 255.0).clamp(0.0, 1.0);
                        let boosted = if n > 0.80 {
                            0.80 + (n - 0.80) * 1.45
                        } else if n < 0.35 {
                            n * 0.82
                        } else {
                            n * 1.03
                        };
                        rgba[i + ch] = clamp_u8(boosted * 255.0);
                    }
                }
            }
        }
        // No Shadow: preserves natural ink/photo colors while flattening uneven lighting
        2 => {
            let integral = build_integral_luma(rgba, width, height);
            let r = (width.min(height) / 12).clamp(20, 96);
            for y in 0..height {
                for x in 0..width {
                    let i = (y * width + x) * 4;
                    let bg = box_mean(&integral, width, height, x, y, r).max(30.0);
                    let scale = (242.0 / bg).clamp(0.9, 2.1);
                    for ch in 0..3 {
                        rgba[i + ch] = clamp_u8(rgba[i + ch] as f32 * scale);
                    }
                }
            }
        }
        // B&W Crisp: adaptive local thresholding for razor-sharp printed text
        3 => {
            let integral = build_integral_luma(rgba, width, height);
            let r = (width.min(height) / 26).clamp(10, 42);
            for y in 0..height {
                for x in 0..width {
                    let i = (y * width + x) * 4;
                    let lum = luma(rgba[i], rgba[i + 1], rgba[i + 2]);
                    let local = box_mean(&integral, width, height, x, y, r);
                    let diff = lum - local;
                    // Smooth anti-aliased ramp around threshold
                    let val = if diff < -18.0 {
                        12.0
                    } else if diff > -4.0 {
                        255.0
                    } else {
                        ((diff + 18.0) / 14.0) * 243.0 + 12.0
                    };
                    let u = clamp_u8(val);
                    rgba[i] = u;
                    rgba[i + 1] = u;
                    rgba[i + 2] = u;
                }
            }
        }
        // Grayscale with auto-level stretch (2%..98%)
        4 => {
            let mut hist = [0u32; 256];
            for i in 0..total {
                let idx = i * 4;
                let g = clamp_u8(luma(rgba[idx], rgba[idx + 1], rgba[idx + 2]));
                hist[g as usize] += 1;
            }
            let low_target = (total as f32 * 0.02) as u32;
            let high_target = (total as f32 * 0.98) as u32;
            let mut acc = 0u32;
            let mut lo = 0f32;
            let mut hi = 255f32;
            let mut found_lo = false;
            for (b, c) in hist.iter().enumerate() {
                acc += c;
                if !found_lo && acc >= low_target {
                    lo = b as f32;
                    found_lo = true;
                }
                if acc >= high_target {
                    hi = b as f32;
                    break;
                }
            }
            let span = (hi - lo).max(32.0);
            for i in 0..total {
                let idx = i * 4;
                let g = luma(rgba[idx], rgba[idx + 1], rgba[idx + 2]);
                let out = clamp_u8(((g - lo) / span) * 255.0);
                rgba[idx] = out;
                rgba[idx + 1] = out;
                rgba[idx + 2] = out;
            }
        }
        // High Contrast Color (great for ID cards, forms & receipts)
        5 => {
            for i in 0..total {
                let idx = i * 4;
                for ch in 0..3 {
                    let v = rgba[idx + ch] as f32;
                    rgba[idx + ch] = clamp_u8((v - 128.0) * 1.42 + 136.0);
                }
            }
        }
        _ => {}
    }

    // Apply user brightness & contrast adjustments on top
    if brightness != 0 || contrast != 0 {
        let b_shift = brightness as f32 * 1.8;
        let c_factor = ((100.0 + contrast as f32) / 100.0).max(0.1);
        for i in 0..total {
            let idx = i * 4;
            for ch in 0..3 {
                let v = (rgba[idx + ch] as f32 - 128.0) * c_factor + 128.0 + b_shift;
                rgba[idx + ch] = clamp_u8(v);
            }
        }
    }
}
