package dev.hydrogen.loader

import kotlin.system.exitProcess

/** Runs inside the Shizuku-spawned process with shell (adb) privileges. */
class UserService : IUserService.Stub() {

    override fun destroy() {
        exitProcess(0)
    }

    override fun exec(cmd: String): String {
        return try {
            val p = Runtime.getRuntime().exec(arrayOf("sh", "-c", cmd))
            val out = p.inputStream.bufferedReader().readText()
            val err = p.errorStream.bufferedReader().readText()
            val code = p.waitFor()
            "$out$err\n[exit $code]"
        } catch (e: Throwable) {
            "error: ${e.message}\n[exit -1]"
        }
    }
}
