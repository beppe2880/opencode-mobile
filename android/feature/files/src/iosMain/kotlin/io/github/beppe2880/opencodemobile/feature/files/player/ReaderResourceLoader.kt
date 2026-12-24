@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package io.github.beppe2880.opencodemobile.feature.files.player

import io.github.beppe2880.opencodemobile.core.domain.FileReader
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCSignatureOverride
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import platform.AVFoundation.AVAssetResourceLoader
import platform.AVFoundation.AVAssetResourceLoaderDelegateProtocol
import platform.AVFoundation.AVAssetResourceLoadingRequest
import platform.Foundation.NSData
import platform.Foundation.NSError
import platform.Foundation.NSURLErrorCannotOpenFile
import platform.Foundation.NSURLErrorDomain
import platform.Foundation.create
import platform.UniformTypeIdentifiers.UTType
import platform.darwin.NSObject

/** Answers AVFoundation's reads of a custom URL from a [FileReader]. Called on the main queue. */
internal class ReaderResourceLoader(private val reader: FileReader, private val name: String) : NSObject(), AVAssetResourceLoaderDelegateProtocol {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val requests = HashMap<AVAssetResourceLoadingRequest, Job>()

    /** The file could not be read; otherwise a failure is about the format. */
    var readFailed = false
        private set

    @ObjCSignatureOverride
    override fun resourceLoader(resourceLoader: AVAssetResourceLoader, shouldWaitForLoadingOfRequestedResource: AVAssetResourceLoadingRequest): Boolean {
        val request = shouldWaitForLoadingOfRequestedResource
        requests[request] = scope.launch {
            try {
                answer(request)
                request.finishLoading()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                readFailed = true
                request.finishLoadingWithError(NSError.errorWithDomain(NSURLErrorDomain, NSURLErrorCannotOpenFile, null))
            } finally {
                requests.remove(request)
            }
        }
        return true
    }

    @ObjCSignatureOverride
    override fun resourceLoader(resourceLoader: AVAssetResourceLoader, didCancelLoadingRequest: AVAssetResourceLoadingRequest) {
        requests.remove(didCancelLoadingRequest)?.cancel()
    }

    fun close() = scope.cancel()

    private suspend fun answer(request: AVAssetResourceLoadingRequest) {
        request.contentInformationRequest?.let { info ->
            info.contentType = contentType()
            info.contentLength = reader.size
            info.byteRangeAccessSupported = true
        }
        val data = request.dataRequest ?: return
        var position = data.requestedOffset
        val end = if (data.requestsAllDataToEndOfResource) reader.size else minOf(reader.size, position + data.requestedLength)
        while (position < end) {
            val bytes = reader.read(position, minOf(end - position, PLAYER_CHUNK_BYTES.toLong()).toInt())
            if (bytes.isEmpty()) break
            data.respondWithData(bytes.usePinned { NSData.create(bytes = it.addressOf(0), length = bytes.size.toULong()) })
            position += bytes.size
        }
    }

    /** The uniform type the player picks its parser by: from the media type, else from the extension. */
    private fun contentType(): String? {
        val mime = reader.mime.takeUnless { it.isEmpty() || it == "application/octet-stream" }
        val type = mime?.let { UTType.typeWithMIMEType(it) }
            ?: name.substringAfterLast('.', "").takeIf { it.isNotEmpty() }?.let { UTType.typeWithFilenameExtension(it) }
        return type?.identifier
    }
}
