package com.aea.guardiaogaleria

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import com.aea.guardiaogaleria.ui.GuardiaoRoot
import com.aea.guardiaogaleria.ui.MainViewModel

class MainActivity : ComponentActivity() {
    private val viewModel by viewModels<MainViewModel> { MainViewModel.factory(application) }

    private val sourcePicker = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) viewModel.setSourceTree(uri)
    }
    private val trashPicker = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) viewModel.setTrashTree(uri)
    }
    private val logPicker = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) viewModel.setLogTree(uri)
    }
    private val permissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestMediaPermissions()
        setContent {
            GuardiaoRoot(
                viewModel = viewModel,
                chooseSource = { sourcePicker.launch(null) },
                chooseTrash = { trashPicker.launch(null) },
                chooseLogs = { logPicker.launch(null) }
            )
        }
    }

    private fun requestMediaPermissions() {
        val requested = if (Build.VERSION.SDK_INT >= 33) {
            arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)
        } else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        permissions.launch(requested)
    }
}
