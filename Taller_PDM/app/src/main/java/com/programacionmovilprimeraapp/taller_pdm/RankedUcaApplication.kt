package com.programacionmovilprimeraapp.taller_pdm

import android.app.Application
import com.programacionmovilprimeraapp.taller_pdm.data.AppProvider

class RankeUcaApplication : Application() {
    val appProvider by lazy { AppProvider(this) }
}