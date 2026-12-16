package com.kibelenny.scry.atv.cli

import com.kibelenny.scry.atv.AtvPairing
import com.kibelenny.scry.atv.AtvRemote
import com.kibelenny.scry.atv.ClientIdentity
import com.kibelenny.scry.atv.keyCode
import com.kibelenny.scry.atv.APPS
import com.kibelenny.scry.atv.videoIdFromLink
import com.kibelenny.scry.atv.youtubeLink
import java.io.File
import java.security.KeyStore
import java.security.cert.X509Certificate
import javax.net.ssl.KeyManagerFactory
import kotlin.system.exitProcess

/**
 * Development tool for the protocol module: drives a TV from this computer with a PKCS#12 identity.
 *
 *   cli pair   <tv ip> <identity.p12> <code file>   pairs; waits for the code to be written to <code file>
 *   cli key    <tv ip> <identity.p12> <key>...      presses keys (home, ok, pause, DPAD_UP, ...)
 *   cli open   <tv ip> <identity.p12> <app|package>
 *   cli play   <tv ip> <identity.p12> <youtube link or id>
 *   cli status <tv ip> <identity.p12>
 *
 * The p12 password is "scry" (it's a throwaway dev identity). The pin is saved beside it as <p12>.pin.
 */
fun main(args: Array<String>) {
    if (args.size < 3) {
        System.err.println("usage: cli pair|key|open|play|status <tv ip> <identity.p12> [args]")
        exitProcess(2)
    }
    val (cmd, host, p12) = args
    val rest = args.drop(3)
    val identity = loadIdentity(File(p12))
    val pinFile = File("$p12.pin")
    try {
        when (cmd) {
            "pair" -> pair(host, identity, File(rest.single()), pinFile)
            else -> {
                val remote = AtvRemote(host, identity, pinFile.takeIf { it.exists() }?.readText()?.trim(),
                    onState = { println("state: $it") })
                remote.connect()
                when (cmd) {
                    "key" -> rest.forEach { remote.sendKey(keyCode(it)); Thread.sleep(250) }
                    "open" -> rest.joinToString(" ").let { remote.launch(APPS[it.lowercase()] ?: it) }
                    "play" -> remote.launch(youtubeLink(videoIdFromLink(rest.joinToString(" "))
                        ?: error("not a YouTube link or id")))
                    "status" -> Unit
                    else -> error("unknown command $cmd")
                }
                Thread.sleep(1500) // let the TV report its state
                println("final: ${remote.state}")
                remote.close()
            }
        }
    } catch (e: Exception) {
        System.err.println("${e::class.simpleName}: ${e.message}")
        exitProcess(1)
    }
}

private fun pair(host: String, identity: ClientIdentity, codeFile: File, pinFile: File) {
    AtvPairing(host, identity, "scry (dev)").use { p ->
        p.start()
        println("The TV is showing a code. Write it to $codeFile")
        codeFile.delete()
        while (!codeFile.exists()) Thread.sleep(300)
        val pin = p.finish(codeFile.readText().trim())
        codeFile.delete()
        pinFile.writeText(pin)
        println("Paired. TV certificate SHA-256: $pin")
    }
}

private fun loadIdentity(file: File): ClientIdentity {
    val password = "scry".toCharArray()
    val ks = KeyStore.getInstance("PKCS12").apply { file.inputStream().use { load(it, password) } }
    val alias = ks.aliases().toList().single()
    val kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm()).apply { init(ks, password) }
    return ClientIdentity(ks.getCertificate(alias) as X509Certificate, kmf.keyManagers)
}
