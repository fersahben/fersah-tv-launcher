package com.example.hizlitv

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.FileNotFoundException

/**
 * Zero-dependency ContentProvider to serve the downloaded update APK to Android's
 * package installer on API 26+ (avoiding FileUriExposedException without androidx.core).
 */
class ApkFileProvider : ContentProvider() {

    companion object {
        const val AUTHORITY = "com.example.hizlitv.apkprovider"
        const val UPDATE_FILE_NAME = "fersah_update.apk"

        fun getUpdateFile(dir: File): File = File(dir, UPDATE_FILE_NAME)

        fun getUpdateUri(): Uri = Uri.parse("content://$AUTHORITY/$UPDATE_FILE_NAME")
    }

    override fun onCreate(): Boolean = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val ctx = context ?: throw FileNotFoundException("No context")
        val dir = ctx.getExternalFilesDir(null) ?: ctx.filesDir
        val file = getUpdateFile(dir)
        if (!file.exists()) throw FileNotFoundException("APK not found: ${file.absolutePath}")
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun getType(uri: Uri): String = "application/vnd.android.package-archive"

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int = 0
}
