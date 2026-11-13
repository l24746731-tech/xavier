package com.example.xavier

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.example.xavier.navigation.XavierNavHost
import com.example.xavier.ui.theme.XavierTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            XavierTheme {
                XavierNavHost()
            }
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun XavierNavHostPreview() {
    XavierTheme {
        XavierNavHost()
    }
}
