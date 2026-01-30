package com.example.vaultdocs.storage

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import java.io.File

object StorageUtils {

    /** Copia un documento elegido por SAF (content://) al almacenamiento interno privado (filesDir). */
    fun importToInternal(context: Context, sourceUri: Uri, outName: String): File {
        val outFile = File(context.filesDir, outName)
        context.contentResolver.openInputStream(sourceUri).use { input ->
            requireNotNull(input) { "No se pudo abrir InputStream" }
            outFile.outputStream().use { output -> input.copyTo(output) }
        }
        return outFile
    }

    /** Crea una URI en MediaStore para que la cámara escriba la imagen (Scoped Storage friendly). */
    fun createImageUri(context: Context): Uri {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "vaultdocs_${System.currentTimeMillis()}.jpg")
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/VaultDocs")
        }
        return context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: error("No se pudo crear URI en MediaStore")
    }

    /** Exporta bytes a una carpeta elegida por el usuario (SAF) usando DocumentFile. */
    fun exportToFolder(context: Context, folderUri: Uri, fileName: String, mime: String, data: ByteArray) {
        val folder = DocumentFile.fromTreeUri(context, folderUri) ?: error("Carpeta inválida")
        val newFile = folder.createFile(mime, fileName) ?: error("No se pudo crear el archivo")
        context.contentResolver.openOutputStream(newFile.uri).use { out ->
            requireNotNull(out)
            out.write(data)
        }
    }

    fun describeDoc(context: Context, uri: Uri): String {
        val doc = DocumentFile.fromSingleUri(context, uri) ?: return "Documento inválido"
        return "name=${doc.name}, type=${doc.type}, size=${doc.length()} bytes, uri=$uri"
    }
}
