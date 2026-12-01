package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.data.local.AppDatabase
import com.example.data.repository.EtfRepository
import com.example.ui.EtfApp
import com.example.ui.EtfViewModel

class MainActivity : ComponentActivity() {

  private val viewModel: EtfViewModel by viewModels {
    val db = AppDatabase.getInstance(applicationContext)
    val repo = EtfRepository(db.etfDao())
    EtfViewModel.Factory(repo)
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      EtfApp(viewModel = viewModel)
    }
  }
}
