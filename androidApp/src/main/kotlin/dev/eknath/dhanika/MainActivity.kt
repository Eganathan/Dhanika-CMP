package dev.eknath.dhanika

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.eknath.dhanika.ui.AddRequest
import dev.eknath.dhanika.widget.ADD_EXPENSE

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) openRequestedForm(intent) // not again after a rotation
        setContent { App() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openRequestedForm(intent)
    }

    private fun openRequestedForm(intent: Intent) {
        if (intent.action == ADD_EXPENSE) AddRequest.ask()
    }
}
