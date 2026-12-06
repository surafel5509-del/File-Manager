package com.xfile.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xfile.app.ui.XFileRoot
import com.xfile.app.ui.theme.XFileTheme
import com.xfile.app.viewmodel.FileViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: FileViewModel = viewModel()
            val themeMode by vm.themeMode.collectAsState()
            val dynamicColor by vm.dynamicColor.collectAsState()
            XFileTheme(themeMode = themeMode, useDynamicColor = dynamicColor) {
                XFileRoot(vm = vm)
            }
        }
    }
}
