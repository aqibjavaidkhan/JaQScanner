package com.jaqscanner.app.core.common

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.Foundation.NSData
import platform.Foundation.NSMutableURLRequest
import platform.Foundation.NSString
import platform.Foundation.NSURL
import platform.Foundation.NSURLSession
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.dataTaskWithRequest
import platform.Foundation.setHTTPMethod
import platform.Foundation.setValue
import kotlin.coroutines.resume

@OptIn(ExperimentalForeignApi::class)
internal actual suspend fun fetchLatestReleaseJson(url: String): String? = suspendCancellableCoroutine { cont ->
    val nsUrl = NSURL.URLWithString(url) ?: run {
        cont.resume(null)
        return@suspendCancellableCoroutine
    }
    val request = NSMutableURLRequest.requestWithURL(nsUrl).apply {
        setHTTPMethod("GET")
        setTimeoutInterval(10.0)
        setValue("application/vnd.github+json", forHTTPHeaderField = "Accept")
        setValue("$APP_NAME-iOS", forHTTPHeaderField = "User-Agent")
    }
    val task = NSURLSession.sharedSession.dataTaskWithRequest(request) { data: NSData?, _, error ->
        if (!cont.isActive) return@dataTaskWithRequest
        if (error != null || data == null) {
            cont.resume(null)
        } else {
            cont.resume(NSString.create(data = data, encoding = NSUTF8StringEncoding)?.toString())
        }
    }
    cont.invokeOnCancellation { task.cancel() }
    task.resume()
}

actual fun ReleaseInfo.preferredDownloadUrl(): String = ipaUrl ?: htmlUrl
