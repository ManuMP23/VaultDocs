package com.example.vaultdocs

import android.net.Uri
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.vaultdocs.data.AppDb
import com.example.vaultdocs.data.VaultItem
import com.example.vaultdocs.databinding.ActivityMainBinding
import com.example.vaultdocs.storage.StorageUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var db: AppDb

    private var pendingPhotoUri: Uri? = null
    private var exportFolderUri: Uri? = null

    private val pickDoc = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            // Persistir permiso de lectura si el usuario lo permite
            try {
                contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) {}

            lifecycleScope.launch { importDocument(uri) }
        } else {
            log("Import cancelado.")
        }
    }

    private val takePicture = registerForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val uri = pendingPhotoUri
        if (success && uri != null) {
            lifecycleScope.launch { savePhotoEntry(uri) }
        } else {
            log("Foto cancelada.")
            pendingPhotoUri = null
        }
    }

    private val pickFolder = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            exportFolderUri = uri
            try {
                contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            } catch (_: SecurityException) {}
            log("Carpeta seleccionada: $uri")
            lifecycleScope.launch { exportLastToFolder() }
        } else {
            log("Selección de carpeta cancelada.")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Gate con biometría antes de mostrar UI
        BiometricAuth(this).authenticate(
            onSuccess = { setupUi() },
            onError = { finish() }
        )
    }

    private fun setupUi() {
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        db = AppDb.get(this)

        binding.btnImport.setOnClickListener {
            pickDoc.launch(arrayOf("*/*"))
        }

        binding.btnTakePhoto.setOnClickListener {
            val uri = StorageUtils.createImageUri(this)
            pendingPhotoUri = uri
            takePicture.launch(uri)
        }

        binding.btnExportLast.setOnClickListener {
            // pide carpeta y exporta el último item (si existe)
            pickFolder.launch(null)
        }

        binding.btnDeleteAll.setOnClickListener {
            lifecycleScope.launch {
                withContext(Dispatchers.IO) {
                    // Borrar archivos internos
                    filesDir.listFiles()?.forEach { it.delete() }
                    db.vaultDao().deleteAll()
                }
                log("Borrado completo (BD + filesDir).")
            }
        }

        log("Listo. Importa un archivo o toma una foto.")
    }

    private suspend fun importDocument(uri: Uri) {
        val desc = StorageUtils.describeDoc(this, uri)
        log("Importando: $desc")

        val id = UUID.randomUUID().toString()
        val outName = "import_${System.currentTimeMillis()}_${id.take(8)}"
        val importedFile = withContext(Dispatchers.IO) {
            StorageUtils.importToInternal(this@MainActivity, uri, outName)
        }

        val mime = contentResolver.getType(uri) ?: "application/octet-stream"
        val displayName = "Documento ${outName}"

        withContext(Dispatchers.IO) {
            db.vaultDao().insert(
                VaultItem(
                    id = id,
                    createdAt = System.currentTimeMillis(),
                    displayName = displayName,
                    mime = mime,
                    internalPath = importedFile.absolutePath,
                    contentUri = uri.toString()
                )
            )
        }

        log("Guardado en interno: ${importedFile.absolutePath}")
    }

    private suspend fun savePhotoEntry(uri: Uri) {
        val id = UUID.randomUUID().toString()
        val item = VaultItem(
            id = id,
            createdAt = System.currentTimeMillis(),
            displayName = "Foto ${System.currentTimeMillis()}",
            mime = "image/jpeg",
            internalPath = null,
            contentUri = uri.toString()
        )
        withContext(Dispatchers.IO) { db.vaultDao().insert(item) }
        log("Foto guardada en MediaStore (uri): $uri")
    }

    private suspend fun exportLastToFolder() {
        val folder = exportFolderUri ?: run {
            log("No hay carpeta seleccionada.")
            return
        }

        val last = withContext(Dispatchers.IO) { db.vaultDao().getLast() }
        if (last == null) {
            log("No hay items para exportar.")
            return
        }

        val bytes = withContext(Dispatchers.IO) {
            when {
                last.internalPath != null -> File(last.internalPath).readBytes()
                last.contentUri != null -> contentResolver.openInputStream(Uri.parse(last.contentUri))?.use { it.readBytes() }
                else -> null
            }
        }

        if (bytes == null) {
            log("No se pudo leer el último item.")
            return
        }

        val safeName = last.displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val fileName = "${safeName}_${last.id.take(6)}"
        val ext = when {
            last.mime == "image/jpeg" -> ".jpg"
            last.mime == "application/pdf" -> ".pdf"
            else -> ""
        }

        withContext(Dispatchers.IO) {
            StorageUtils.exportToFolder(
                context = this@MainActivity,
                folderUri = folder,
                fileName = fileName + ext,
                mime = last.mime,
                data = bytes
            )
        }

        log("Exportado a carpeta (SAF) ✔")
    }

    private fun log(msg: String) {
        binding.log.append(msg + "\n")
    }
}
