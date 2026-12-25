package com.tangtingtung.readmate.data.framework

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.widget.Toast
import com.tangtingtung.readmate.R
import com.tangtingtung.readmate.domain.OpenCount
import com.tangtingtung.readmate.domain.UriRefCount
import com.tangtingtung.readmate.domain.model.FileEntry
import com.tangtingtung.readmate.domain.model.FileType
import java.io.File
import java.io.FileOutputStream

/**
 * Android framework facade for operations that require a [ContentResolver] or other
 * platform APIs.
 *
 * This class is the single point where platform-specific side effects (URI permission
 * management, thumbnail generation, intent dispatch) are isolated from the domain and
 * repository layers. Pure domain logic lives in the `domain` package; this class
 * delegates to those pure functions and applies their results against the platform.
 *
 * # Responsibilities covered by this task (12.1)
 *
 * - [releasePersistablePermission]: releases a SAF persistable URI permission when the
 *   reference count drops to zero (using [UriRefCount.shouldRelease]).
 *
 * # Responsibilities covered by this task (12.2)
 *
 * - [openFile]: constructs an `ACTION_VIEW` Intent with `FLAG_GRANT_READ_URI_PERMISSION`,
 *   wraps it in `createChooser` (R16.5), dispatches it, and catches
 *   [ActivityNotFoundException] with a localized message (R2.2).  Returns `true` on
 *   successful dispatch and `false` otherwise (R2.3, R2.4).
 * - [shareFile]: constructs an `ACTION_SEND` Intent with `FLAG_GRANT_READ_URI_PERMISSION`
 *   and the entry's MIME type, wraps it in `createChooser`, and dispatches it (R16.3).
 * - [applyOpenDispatch]: pure convenience that calls [OpenCount.onDispatch] and
 *   persists the updated entry via the supplied suspend function; intended to be called
 *   by the Repository/ViewModel after [openFile] returns `true`.
 *
 * # Responsibilities covered by this task (12.3)
 *
 * - [generateThumbnail]: generates an Original Thumbnail from the first PDF page or a
 *   video frame and stores it at `files/thumbnails/<entryId>.jpg` (R11.1, R11.3).
 * - [deleteThumbnail]: removes the cached thumbnail for a deleted entry (R3.2).
 * - [isUriReadable]: probes a URI for readability to detect broken links (R4.1).
 * - [saveCoverImage]: saves a scaled copy of a user-chosen image to
 *   `files/covers/<categoryId>.jpg` (R9.3, R9.5).
 * - [deleteCoverImage]: removes the custom cover for a deleted category.
 *
 * Requirements: 1.3, 2.1, 2.2, 2.3, 2.4, 3.2, 3.3, 3.4, 4.1, 9.3, 9.5, 10.1, 11.1,
 *               11.3, 16.3, 16.5
 */
class AndroidFacade(
    private val contentResolver: ContentResolver,
) {

    // -------------------------------------------------------------------------
    // URI permission management (Requirements: 1.3, 3.3, 3.4)
    // -------------------------------------------------------------------------

    /**
     * Releases the persistable read URI permission for [uri] if no entry in
     * [remainingEntries] still references it.
     *
     * Call this after a [FileEntry] is deleted from the catalog, passing the catalog
     * entries that survive the deletion as [remainingEntries].
     *
     * Uses [UriRefCount.shouldRelease] to decide whether to release, ensuring the
     * permission is retained as long as at least one other entry still needs it.
     *
     * Errors are swallowed: if the permission was never taken (e.g., the provider did
     * not support persistable grants) the call is a no-op.
     *
     * Requirements: 3.3, 3.4
     *
     * @param uri              The SAF document URI of the removed File Entry.
     * @param remainingEntries The catalog entries that survive after the removal.
     */
    fun releasePersistablePermission(uri: String, remainingEntries: List<FileEntry>) {
        if (UriRefCount.shouldRelease(uri, remainingEntries)) {
            try {
                contentResolver.releasePersistableUriPermission(
                    Uri.parse(uri),
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            } catch (_: SecurityException) {
                // Permission was never taken or already released; treat as a no-op.
            }
        }
    }

    /**
     * Takes a persistable read URI permission for [uri].
     *
     * Exposed here for cases where the Repository (not the SAF launcher) needs to
     * re-take a permission — e.g., after a Relink operation (R4.4).
     *
     * Errors are swallowed: if the provider does not support persistable grants the
     * entry is still created; a later broken-link probe will catch inaccessible URIs.
     *
     * Requirements: 1.3, 4.4
     *
     * @param uri The SAF document URI for which to take the permission.
     */
    fun takePersistablePermission(uri: String) {
        try {
            contentResolver.takePersistableUriPermission(
                Uri.parse(uri),
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        } catch (_: SecurityException) {
            // Provider does not support persistable grants; treat gracefully.
        }
    }

    // -------------------------------------------------------------------------
    // Intent dispatch (Requirements: 2.1, 2.2, 2.3, 2.4, 16.3, 16.5)
    // -------------------------------------------------------------------------

    /**
     * Opens [entry]'s linked file in another app using an `ACTION_VIEW` Intent.
     *
     * - Grants `FLAG_GRANT_READ_URI_PERMISSION` on the intent so the receiving app
     *   can read the SAF URI (R2.1).
     * - Wraps the intent in `createChooser` so the system app chooser is always
     *   shown, fulfilling R16.5 for the "open with another app" per-file-menu action.
     * - If no installed app can handle the type, catches [ActivityNotFoundException],
     *   shows a clear localized message via a Toast, and returns `false` without
     *   crashing (R2.2).
     * - Returns `true` on successful dispatch, `false` otherwise.  The caller MUST
     *   use the return value to decide whether to record last-opened / open-count
     *   (R2.3, R2.4).
     *
     * [context] MUST be an [Activity] (or a Context that can start activities).
     * Pass [Activity] instances to avoid the need for `FLAG_ACTIVITY_NEW_TASK`.
     *
     * Requirements: 2.1, 2.2, 2.3, 2.4, 16.5
     */
    fun openFile(context: Context, entry: FileEntry): Boolean {
        val uri = Uri.parse(entry.uri)
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, entry.mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooserTitle = context.getString(R.string.open_with)
        val chooser = Intent.createChooser(viewIntent, chooserTitle)
        return try {
            context.startActivity(chooser)
            true
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(
                context,
                context.getString(R.string.error_no_app_to_open),
                Toast.LENGTH_LONG,
            ).show()
            false
        }
    }

    /**
     * Shares [entry]'s linked file to another app using an `ACTION_SEND` Intent.
     *
     * - Grants `FLAG_GRANT_READ_URI_PERMISSION` so the receiving app can read the
     *   SAF URI (R16.3).
     * - Wraps the intent in `createChooser` so the app chooser is always shown.
     * - If no app can handle the share, catches [ActivityNotFoundException] and
     *   shows a localized Toast without crashing.
     *
     * Requirements: 16.3
     */
    fun shareFile(context: Context, entry: FileEntry) {
        val uri = Uri.parse(entry.uri)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = entry.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooserTitle = context.getString(R.string.share_via)
        val chooser = Intent.createChooser(sendIntent, chooserTitle)
        try {
            context.startActivity(chooser)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(
                context,
                context.getString(R.string.error_no_app_to_open),
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    /**
     * Applies the open-dispatch result to [entry] via [OpenCount.onDispatch] and
     * persists the updated entry using [persist].
     *
     * Call this after [openFile] returns `true`.  When [success] is `false` (the
     * intent was not dispatched), [entry] is returned unchanged and [persist] is
     * never invoked, satisfying R2.4.
     *
     * This helper is provided here so the Repository/ViewModel (task 13) can call
     * a single method to both compute and save the updated entry.
     *
     * Requirements: 2.3, 2.4
     *
     * @param entry   The File Entry whose open action was dispatched.
     * @param success Whether [openFile] returned `true`.
     * @param now     Epoch-millis timestamp for the last-opened field.
     * @param persist Suspend function that persists an updated [FileEntry] to the DAO.
     * @return The (possibly updated) [FileEntry].
     */
    suspend fun applyOpenDispatch(
        entry: FileEntry,
        success: Boolean,
        now: Long = System.currentTimeMillis(),
        persist: suspend (FileEntry) -> Unit,
    ): FileEntry {
        val updated = OpenCount.onDispatch(entry, success, now)
        if (success) {
            persist(updated)
        }
        return updated
    }

    // -------------------------------------------------------------------------
    // Thumbnail generation and deletion (Requirements: 3.2, 11.1, 11.3)
    // -------------------------------------------------------------------------

    /**
     * Generates an Original Thumbnail for [entryId] from the content at [uri].
     *
     * - For [FileType.PDF]: opens the URI via a [ParcelFileDescriptor], renders
     *   page 0 with [PdfRenderer], and compresses the resulting [Bitmap] to JPEG.
     * - For [FileType.VIDEO]: uses [MediaMetadataRetriever] with the content URI and
     *   calls `getFrameAtTime(0)` to capture one frame.
     * - All other file types return `null` immediately (they use a File-type Icon).
     *
     * The thumbnail is stored at `${context.filesDir}/thumbnails/<entryId>.jpg` at
     * JPEG quality 80 with the longest dimension capped at 480 px.
     *
     * Any exception is caught and returns `null` — the caller MUST NOT fail the add
     * operation when this returns `null` (R11.3).
     *
     * This function is a plain (non-suspend) function so the caller (Repository /
     * ViewModel) manages the coroutine scope and dispatcher ([Dispatchers.IO]).
     *
     * Requirements: 11.1, 11.3
     *
     * @param context  Application or activity context.
     * @param entryId  The File Entry ID used as the thumbnail file name.
     * @param uri      The SAF document URI of the file.
     * @param fileType The resolved [FileType] of the file.
     * @return The absolute path of the saved thumbnail, or `null` on any failure.
     */
    fun generateThumbnail(
        context: Context,
        entryId: Long,
        uri: Uri,
        fileType: FileType,
    ): String? {
        return try {
            when (fileType) {
                FileType.PDF -> generatePdfThumbnail(context, entryId, uri)
                FileType.VIDEO -> generateVideoThumbnail(context, entryId, uri)
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun generatePdfThumbnail(context: Context, entryId: Long, uri: Uri): String? {
        var pfd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        var page: PdfRenderer.Page? = null
        return try {
            pfd = context.contentResolver.openFileDescriptor(uri, "r") ?: return null
            renderer = PdfRenderer(pfd)
            if (renderer.pageCount == 0) return null
            page = renderer.openPage(0)

            val (width, height) = scaledDimensions(page.width, page.height, maxDim = 480)
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

            saveBitmapAsJpeg(context, bitmap, thumbnailFile(context, entryId), quality = 80)
        } finally {
            page?.close()
            renderer?.close()
            pfd?.close()
        }
    }

    private fun generateVideoThumbnail(context: Context, entryId: Long, uri: Uri): String? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val frame = retriever.getFrameAtTime(0) ?: return null
            val (width, height) = scaledDimensions(frame.width, frame.height, maxDim = 480)
            val scaled = Bitmap.createScaledBitmap(frame, width, height, true)
            saveBitmapAsJpeg(context, scaled, thumbnailFile(context, entryId), quality = 80)
        } finally {
            retriever.release()
        }
    }

    /**
     * Deletes the cached Original Thumbnail for [entryId] if it exists.
     *
     * Called when a File Entry is removed from the catalog (R3.2).
     *
     * Requirements: 3.2
     */
    fun deleteThumbnail(context: Context, entryId: Long) {
        thumbnailFile(context, entryId).takeIf { it.exists() }?.delete()
    }

    // -------------------------------------------------------------------------
    // Broken-link readability probe (Requirement: 4.1)
    // -------------------------------------------------------------------------

    /**
     * Probes [uri] for readability by opening it for reading and closing immediately.
     *
     * Returns `true` when the URI is readable; `false` on any exception, including
     * [java.io.FileNotFoundException] and [SecurityException].
     *
     * When this returns `false` the caller should set `broken = true` on the entry.
     *
     * Requirements: 4.1
     */
    fun isUriReadable(context: Context, uri: Uri): Boolean {
        return try {
            val stream = context.contentResolver.openInputStream(uri) ?: return false
            stream.close()
            true
        } catch (_: Exception) {
            false
        }
    }

    // -------------------------------------------------------------------------
    // Custom cover image (Requirements: 9.3, 9.5)
    // -------------------------------------------------------------------------

    /**
     * Saves a scaled copy of the image at [sourceUri] as the custom cover for
     * [categoryId].
     *
     * The image is scaled so the longest dimension is at most 512 px, preserving
     * aspect ratio, then compressed to JPEG at quality 85 and stored at
     * `${context.filesDir}/covers/<categoryId>.jpg`.
     *
     * Any existing cover for the same category is overwritten.
     *
     * Returns the absolute path on success, `null` on any failure.
     *
     * Requirements: 9.3, 9.5
     */
    fun saveCoverImage(context: Context, categoryId: Long, sourceUri: Uri): String? {
        return try {
            val bitmap = context.contentResolver.openInputStream(sourceUri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: return null

            val (width, height) = scaledDimensions(bitmap.width, bitmap.height, maxDim = 512)
            val scaled = Bitmap.createScaledBitmap(bitmap, width, height, true)
            saveBitmapAsJpeg(context, scaled, coverFile(context, categoryId), quality = 85)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Deletes the custom cover image for [categoryId] if it exists.
     *
     * Called when a category is deleted so internal storage is not leaked.
     */
    fun deleteCoverImage(context: Context, categoryId: Long) {
        coverFile(context, categoryId).takeIf { it.exists() }?.delete()
    }

    // -------------------------------------------------------------------------
    // Internal storage helpers
    // -------------------------------------------------------------------------

    private fun thumbnailFile(context: Context, entryId: Long): File =
        File(context.filesDir, "thumbnails/$entryId.jpg")

    private fun coverFile(context: Context, categoryId: Long): File =
        File(context.filesDir, "covers/$categoryId.jpg")

    /**
     * Compresses [bitmap] as JPEG at [quality] into [dest], creating parent directories
     * as needed.
     *
     * Returns the absolute path of [dest] on success, `null` if the write fails.
     */
    private fun saveBitmapAsJpeg(context: Context, bitmap: Bitmap, dest: File, quality: Int): String? {
        dest.parentFile?.mkdirs()
        return try {
            FileOutputStream(dest).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
            }
            dest.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Returns (width, height) scaled so the longest dimension does not exceed [maxDim],
     * preserving the original aspect ratio. Returns the original dimensions when both
     * sides are already within [maxDim].
     */
    private fun scaledDimensions(origWidth: Int, origHeight: Int, maxDim: Int): Pair<Int, Int> {
        if (origWidth <= 0 || origHeight <= 0) return Pair(maxDim, maxDim)
        val longest = maxOf(origWidth, origHeight)
        if (longest <= maxDim) return Pair(origWidth, origHeight)
        val scale = maxDim.toFloat() / longest
        return Pair(
            maxOf(1, (origWidth * scale).toInt()),
            maxOf(1, (origHeight * scale).toInt()),
        )
    }
}
