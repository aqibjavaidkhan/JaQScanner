package com.jaqscanner.app.data

import coil3.ImageLoader
import coil3.Uri
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.request.Options
import coil3.size.pxOrElse
import com.jaqscanner.app.domain.repository.ALL_PHOTOS
import com.jaqscanner.app.domain.repository.PhotoAlbum
import com.jaqscanner.app.domain.repository.PhotoLibrary
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okio.Buffer
import okio.IOException
import platform.CoreGraphics.CGSizeMake
import platform.Foundation.NSData
import platform.Foundation.NSSortDescriptor
import platform.Photos.PHAsset
import platform.Photos.PHAssetCollection
import platform.Photos.PHAssetCollectionSubtypeAny
import platform.Photos.PHAssetCollectionSubtypeSmartAlbumUserLibrary
import platform.Photos.PHAssetCollectionTypeAlbum
import platform.Photos.PHAssetCollectionTypeSmartAlbum
import platform.Photos.PHAssetMediaTypeImage
import platform.Photos.PHFetchOptions
import platform.Photos.PHFetchResult
import platform.Photos.PHImageContentModeAspectFill
import platform.Photos.PHImageManager
import platform.Photos.PHImageRequestOptions
import platform.Photos.PHImageRequestOptionsDeliveryModeHighQualityFormat
import platform.Photos.PHImageRequestOptionsResizeModeFast
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation
import platform.posix.memcpy
import kotlin.coroutines.resume

private const val SCHEME = "ph"
private const val ADDRESS = "$SCHEME://"
private const val THUMBNAIL_SIDE = 360

internal class IosPhotoLibrary(private val io: CoroutineDispatcher) : PhotoLibrary {
    override suspend fun albums(): List<PhotoAlbum> = withContext(io) {
        val newestFirst = PHFetchOptions().apply {
            sortDescriptors = listOf(NSSortDescriptor.sortDescriptorWithKey("creationDate", ascending = false))
        }
        val all = PhotoAlbum(ALL_PHOTOS, ALL_PHOTOS, PHAsset.fetchAssetsWithMediaType(PHAssetMediaTypeImage, newestFirst).photos())
        val collections = listOf(PHAssetCollectionTypeSmartAlbum, PHAssetCollectionTypeAlbum)
            .flatMap { PHAssetCollection.fetchAssetCollectionsWithType(it, PHAssetCollectionSubtypeAny, null).items<PHAssetCollection>() }
            .filter { it.assetCollectionSubtype != PHAssetCollectionSubtypeSmartAlbumUserLibrary }  // The same as all photos.
        listOf(all) + collections
            .map { PhotoAlbum(it.localIdentifier, it.localizedTitle.orEmpty(), PHAsset.fetchAssetsInAssetCollection(it, newestFirst).photos()) }
            .filter { it.photos.isNotEmpty() }
            .sortedBy { it.name }
    }

    private fun PHFetchResult.photos(): List<String> =
        items<PHAsset>().filter { it.mediaType == PHAssetMediaTypeImage }.map { ADDRESS + it.localIdentifier }

    @Suppress("UNCHECKED_CAST")
    private fun <T> PHFetchResult.items(): List<T> = List(count.toInt()) { objectAtIndex(it.toULong()) as T }
}

internal fun photoAsset(address: String): PHAsset? {
    if (!address.startsWith(ADDRESS)) return null
    return PHAsset.fetchAssetsWithLocalIdentifiers(listOf(address.removePrefix(ADDRESS)), null).firstObject as? PHAsset
}

/** The photo as it was taken, fetched from iCloud when it is not on the device. */
internal suspend fun originalOf(asset: PHAsset): NSData? = suspendCancellableCoroutine { waiting ->
    val options = PHImageRequestOptions().apply { networkAccessAllowed = true }
    PHImageManager.defaultManager().requestImageDataAndOrientationForAsset(asset, options) { data, _, _, _ ->
        if (waiting.isActive) waiting.resume(data)
    }
}

/** Shows thumbnails of library photos through the image loader. */
@OptIn(ExperimentalForeignApi::class)
internal class PhotoFetcher(private val address: String, private val options: Options) : Fetcher {
    override suspend fun fetch(): FetchResult {
        val asset = photoAsset(address) ?: throw IOException("The photo is gone")
        val side = options.size.width.pxOrElse { THUMBNAIL_SIDE }.toDouble()
        val image = thumbnail(asset, side) ?: throw IOException("No thumbnail")
        val jpeg = UIImageJPEGRepresentation(image, 0.9) ?: throw IOException("No thumbnail")
        return SourceFetchResult(ImageSource(Buffer().write(jpeg.toByteArray()), options.fileSystem), "image/jpeg", DataSource.DISK)
    }

    private suspend fun thumbnail(asset: PHAsset, side: Double): UIImage? = suspendCancellableCoroutine { waiting ->
        val request = PHImageRequestOptions().apply {
            networkAccessAllowed = true
            deliveryMode = PHImageRequestOptionsDeliveryModeHighQualityFormat
            resizeMode = PHImageRequestOptionsResizeModeFast
        }
        PHImageManager.defaultManager().requestImageForAsset(asset, CGSizeMake(side, side), PHImageContentModeAspectFill, request) { image, _ ->
            if (waiting.isActive) waiting.resume(image)
        }
    }

    private fun NSData.toByteArray(): ByteArray = ByteArray(length.toInt()).also { target ->
        if (target.isNotEmpty()) target.usePinned { memcpy(it.addressOf(0), bytes, length) }
    }

    object Factory : Fetcher.Factory<Uri> {
        override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? =
            if (data.scheme == SCHEME) PhotoFetcher(data.toString(), options) else null
    }
}
