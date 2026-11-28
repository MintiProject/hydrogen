package dev.hydrogen.loader

import android.content.Context

object Prefs {
    const val PLAY_STORE = "com.android.vending"

    private fun sp(c: Context) = c.getSharedPreferences("hydrogen", Context.MODE_PRIVATE)

    fun size(c: Context) = sp(c).getInt("size", 60)
    fun setSize(c: Context, v: Int) = sp(c).edit().putInt("size", v).apply()

    fun opacity(c: Context) = sp(c).getFloat("opacity", 1f)
    fun setOpacity(c: Context, v: Float) = sp(c).edit().putFloat("opacity", v).apply()

    fun posX(c: Context) = sp(c).getInt("x", -1)
    fun posY(c: Context) = sp(c).getInt("y", -1)
    fun setPos(c: Context, x: Int, y: Int) = sp(c).edit().putInt("x", x).putInt("y", y).apply()

    fun patched(c: Context): Set<String> = HashSet(sp(c).getStringSet("patched", emptySet()) ?: emptySet())
    fun setPatched(c: Context, s: Set<String>) = sp(c).edit().putStringSet("patched", HashSet(s)).apply()

    fun original(c: Context, pkg: String): String? = sp(c).getString("orig_$pkg", null)
    fun setOriginal(c: Context, pkg: String, v: String) = sp(c).edit().putString("orig_$pkg", v).apply()
}
