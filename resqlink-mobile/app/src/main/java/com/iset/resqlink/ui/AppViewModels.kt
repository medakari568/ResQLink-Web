package com.iset.resqlink.ui

import android.content.Context
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.iset.resqlink.AppContainer
import com.iset.resqlink.ResQLinkApp

/** Gives a composable access to the repositories (used to build ViewModels). */
@Composable
fun appContainer(): AppContainer = (LocalContext.current.applicationContext as ResQLinkApp).container

val Context.container: AppContainer get() = (applicationContext as ResQLinkApp).container

fun Context.toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
