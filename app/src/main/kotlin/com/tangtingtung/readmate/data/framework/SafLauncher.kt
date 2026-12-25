package com.tangtingtung.readmate.data.framework

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import com.tangtingtung.readmate.domain.model.AddFiles

/**
 * Wraps [ActivityResultContracts.OpenMultipleDocuments] for the SAF file-picker.
 *
 * Must be created during [ComponentActivity.onCreate] (before the activity starts),
 * which is the contract for [ActivityResultLauncher] registration.
 *
 * On a successful pick, [takePersistablePermissions] is called automatically for each
 * returned URI so that the app retains long-lived read access to those files.
 *
 * # Accepted MIME types
 *
 * The launcher passes the full set of accepted MIME types to [OpenMultipleDocuments]
 * so the system file-picker only surfaces compatible files:
 *
 * - `application/pdf`
 * - `application/msword`, `application/vnd.openxmlformats-officedocument.wordprocessingml.document`
 * - `application/vnd.ms-excel`, `application/vnd.openxmlformats-officedocument.spreadsheetml.sheet`
 * - `application/vnd.ms-powerpoint`, `application/vnd.openxmlformats-officedocument.presentationml.presentation`
 * - `application/epub+zip`
 * - `text/plain`
 * - video (all subtypes)
 * - audio (all subtypes)
 *
 * Requirements: 1.1, 1.2, 1.3, 10.1, 10.2
 */
class SafLauncher(
    activity: ComponentActivity,
    private val contentResolver: ContentResolver,
    private val onFilesPicked: (List<AddFiles.Candidate>) -> Unit,
) {

    /**
     * Full list of accepted MIME types shown to the SAF file-picker.
     *
     * Corresponds to the accepted types in [AddFiles.accepts]:
     * PDF, Word, Excel, PowerPoint, EPUB, plain-text, video and audio.
     *
     * Requirements: 10.2
     */
    val acceptedMimeTypes: Array<String> get() = ACCEPTED_MIME_TYPES.copyOf()

    companion object {
        /** Shared with the single-file Relink picker so both pickers accept the same types. */
        val ACCEPTED_MIME_TYPES: Array<String> = arrayOf(
            // PDF
            "application/pdf",
            // Word
            "application/msword",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            // Excel
            "application/vnd.ms-excel",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            // PowerPoint
            "application/vnd.ms-powerpoint",
            "application/vnd.openxmlformats-officedocument.presentationml.presentation",
            // EPUB
            "application/epub+zip",
            // Plain text
            "text/plain",
            // Video (all subtypes)
            "video/*",
            // Audio (all subtypes)
            "audio/*",
        )
    }

    private val launcher: ActivityResultLauncher<Array<String>> =
        activity.registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            if (uris.isNullOrEmpty()) return@registerForActivityResult

            // Take a persistable read permission for each picked URI immediately.
            // This must happen in the activity-result callback before the URI is
            // passed further, because the transient grant expires after the callback.
            val candidates = uris.mapNotNull { uri ->
                takePersistablePermission(uri)
                buildCandidate(uri)
            }

            onFilesPicked(candidates)
        }

    /**
     * Launches the system file-picker, allowing the user to select one or many files.
     *
     * Requirements: 10.1
     */
    fun launch() {
        launcher.launch(acceptedMimeTypes)
    }

    // -------------------------------------------------------------------------
    // Internal helpers
    // -------------------------------------------------------------------------

    /**
     * Takes a persistable read URI permission for [uri].
     *
     * Called immediately after each URI is returned by the SAF picker.
     * Errors are silently swallowed: if the system refuses the grant (e.g., the
     * provider does not support persistable permissions) the URI may still be
     * usable for the current session; a later broken-link probe will catch it.
     *
     * Requirements: 1.3
     */
    private fun takePersistablePermission(uri: Uri) {
        try {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: SecurityException) {
            // Some providers do not support persistable grants; treat gracefully.
        }
    }

    /**
     * Builds an [AddFiles.Candidate] by querying the content resolver for
     * [android.provider.OpenableColumns.DISPLAY_NAME] and the MIME type of [uri].
     *
     * Returns null if the URI cannot be queried (e.g., provider gone); such URIs
     * are simply omitted from the candidate list.
     */
    private fun buildCandidate(uri: Uri): AddFiles.Candidate? {
        return try {
            val displayName = resolveDisplayName(uri)
            val mime = contentResolver.getType(uri) ?: "application/octet-stream"
            AddFiles.Candidate(
                uri = uri.toString(),
                displayName = displayName,
                mime = mime,
                sizeBytes = resolveSizeBytes(uri),
            )
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Queries the content resolver for the display name of [uri].
     * Falls back to the last path segment when the query returns nothing.
     */
    private fun resolveDisplayName(uri: Uri): String {
        contentResolver.query(
            uri,
            arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (nameIndex >= 0) {
                    val name = cursor.getString(nameIndex)
                    if (!name.isNullOrBlank()) return name
                }
            }
        }
        // Fallback: last path segment of the URI
        return uri.lastPathSegment ?: uri.toString()
    }

    /**
     * Reads the size of [uri] from the document provider
     * ([android.provider.OpenableColumns.SIZE]), falling back to the asset file
     * descriptor length. Returns null when neither reports a size, so the UI can
     * show an honest unknown placeholder instead of a made-up number.
     */
    private fun resolveSizeBytes(uri: Uri): Long? {
        try {
            contentResolver.query(
                uri,
                arrayOf(android.provider.OpenableColumns.SIZE),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val sizeIndex = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
                    if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                        val size = cursor.getLong(sizeIndex)
                        if (size >= 0) return size
                    }
                }
            }
        } catch (_: Exception) {
            // Fall through to the descriptor length.
        }
        return try {
            contentResolver.openAssetFileDescriptor(uri, "r")?.use { descriptor ->
                descriptor.length.takeIf { it >= 0 }
            }
        } catch (_: Exception) {
            null
        }
    }
}
