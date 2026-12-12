package app.orbis

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Связь с приложением VPN Hub: узнать, включён ли VPN, и включить или выключить его одним нажатием. */
object HubLink {
    const val PKG = "app.vpnhub"

    fun installed(ctx: Context): Boolean =
        runCatching { ctx.packageManager.getPackageInfo(PKG, 0); true }.getOrDefault(false)

    /** Включён ли какой-либо VPN на телефоне (VPN Hub или другой). */
    fun vpnActive(ctx: Context): Boolean {
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
    }

    /** Просит VPN Hub переключить VPN. Возвращает false, если VPN Hub не установлен или не умеет принимать команды. */
    fun toggle(ctx: Context): Boolean {
        if (!installed(ctx)) return false
        val i = Intent("app.vpnhub.TOGGLE")
            .setClassName(PKG, "$PKG.RemoteActivity")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { ctx.startActivity(i); true }.getOrDefault(false)
    }

    fun open(ctx: Context) {
        val i = ctx.packageManager.getLaunchIntentForPackage(PKG)
        if (i == null) {
            Toast.makeText(ctx, "VPN Hub не установлен", Toast.LENGTH_SHORT).show()
            return
        }
        ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/** Состояние кнопки VPN в интерфейсе Orbis. */
object VpnUi {
    var on by mutableStateOf(false)
    var pending by mutableStateOf(false)

    fun tap(ctx: Context) {
        if (!HubLink.installed(ctx)) {
            Toast.makeText(ctx, "VPN Hub не установлен", Toast.LENGTH_SHORT).show()
            return
        }
        pending = true
        if (!HubLink.toggle(ctx)) {
            pending = false
            Toast.makeText(ctx, "Обнови VPN Hub до версии с управлением из браузера", Toast.LENGTH_LONG).show()
        }
    }
}
