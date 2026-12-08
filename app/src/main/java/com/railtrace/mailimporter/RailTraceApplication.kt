package com.railtrace.mailimporter

import android.app.Application
import com.railtrace.mailimporter.diagnostics.Diagnostics
import com.railtrace.mailimporter.mail.AngusMailGateway
import com.railtrace.mailimporter.mail.ScanRepository
import com.railtrace.mailimporter.security.CryptoManager
import com.railtrace.mailimporter.storage.AccountRepository
import com.railtrace.mailimporter.storage.AppDatabase

class RailTraceApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

class AppContainer(application: Application) {
    val crypto = CryptoManager()
    val database = AppDatabase.create(application)
    val diagnostics = Diagnostics(application)
    val accountRepository = AccountRepository(database.dao(), crypto)
    val mailGateway = AngusMailGateway(accountRepository)
    val scanRepository = ScanRepository(
        accounts = accountRepository,
        dao = database.dao(),
        gateway = mailGateway,
        crypto = crypto,
        diagnostics = diagnostics,
    )
}

