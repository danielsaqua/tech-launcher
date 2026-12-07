package com.techlauncher.tv

import android.content.ComponentName
import android.content.Context
import android.inputmethodservice.InputMethodService
import android.provider.Settings
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo

/** Teclado do Saquá Launcher, feito para o controle remoto. */
class TvKeyboardService : InputMethodService() {
    private var view: KeyboardView? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    /** Há um campo de texto aberto com este teclado na tela. */
    fun canType(): Boolean = isInputViewShown && currentInputConnection != null

    fun commitFromPhone(s: String) = commit(s)

    fun refreshView() {
        view?.refreshText()
    }

    fun currentText(): String {
        val ic = currentInputConnection ?: return ""
        return (ic.getTextBeforeCursor(200, 0) ?: "").toString() + (ic.getTextAfterCursor(200, 0) ?: "")
    }

    override fun onCreateInputView(): View {
        val v = KeyboardView(this)
        view = v
        return v
    }

    // nunca usar o modo tela cheia (o próprio teclado mostra o texto)
    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        view?.onStart(info)
    }

    override fun onUpdateSelection(
        oldSelStart: Int, oldSelEnd: Int, newSelStart: Int, newSelEnd: Int,
        candidatesStart: Int, candidatesEnd: Int,
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        view?.refreshText()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val v = view
        if (isInputViewShown && v != null && v.onRemoteKeyDown(keyCode, event)) return true
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        val v = view
        if (isInputViewShown && v != null && v.onRemoteKeyUp(keyCode)) return true
        return super.onKeyUp(keyCode, event)
    }

    // ---------------------------------------------------------------- ações no campo de texto

    fun commit(s: String) {
        currentInputConnection?.commitText(s, 1)
    }

    fun deleteOne() {
        val ic = currentInputConnection ?: return
        val sel = ic.getSelectedText(0)
        if (!sel.isNullOrEmpty()) ic.commitText("", 1) else ic.deleteSurroundingText(1, 0)
    }

    fun clearAll() {
        currentInputConnection?.deleteSurroundingText(10_000, 10_000)
    }

    fun replaceAll(s: String) {
        val ic = currentInputConnection ?: return
        ic.beginBatchEdit()
        ic.deleteSurroundingText(10_000, 10_000)
        ic.commitText(s, 1)
        ic.endBatchEdit()
    }

    fun moveCursor(dir: Int) {
        val ic = currentInputConnection ?: return
        val code = if (dir < 0) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
        view?.refreshText()
    }

    /** Buscar / Ir / OK: guarda nos recentes e executa a ação do campo. */
    fun enter(password: Boolean) {
        val ic = currentInputConnection ?: return
        if (!password) {
            val full = ((ic.getTextBeforeCursor(200, 0) ?: "").toString() + (ic.getTextAfterCursor(200, 0) ?: "")).trim()
            if (full.isNotEmpty()) addRecent(full)
        }
        val ei = currentInputEditorInfo
        val action = ei.imeOptions and EditorInfo.IME_MASK_ACTION
        val noEnterAction = ei.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION != 0
        if (!noEnterAction && action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) {
            ic.performEditorAction(action)
        } else {
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
        }
    }

    // ---------------------------------------------------------------- recentes

    fun recents(): List<String> =
        getSharedPreferences(Backup.PREFS_NAME, MODE_PRIVATE).getString("kb_recents", "")!!
            .split('\n').filter { it.isNotBlank() }

    private fun addRecent(s: String) {
        val list = (listOf(s.take(40)) + recents().filter { !it.equals(s, ignoreCase = true) }).take(6)
        getSharedPreferences(Backup.PREFS_NAME, MODE_PRIVATE).edit()
            .putString("kb_recents", list.joinToString("\n")).apply()
    }

    companion object {
        @Volatile
        var instance: TvKeyboardService? = null

        fun component(ctx: Context) = ComponentName(ctx, TvKeyboardService::class.java)

        fun isDefault(ctx: Context): Boolean {
            val cur = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD) ?: return false
            val cn = component(ctx)
            return cur.equals(cn.flattenToString(), true) || cur.equals(cn.flattenToShortString(), true)
        }

        /** Liga ou desliga como teclado padrão (precisa da permissão do comando de configuração). */
        fun setDefault(ctx: Context, on: Boolean): Boolean {
            if (!Optimizer.canWriteSecure(ctx)) return false
            return try {
                val cr = ctx.contentResolver
                val prefs = ctx.getSharedPreferences(Backup.PREFS_NAME, Context.MODE_PRIVATE)
                val me = component(ctx).flattenToShortString()
                val meLong = component(ctx).flattenToString()
                val current = Settings.Secure.getString(cr, Settings.Secure.DEFAULT_INPUT_METHOD) ?: ""
                if (on) {
                    if (!current.equals(me, true) && !current.equals(meLong, true) && current.isNotEmpty()) {
                        prefs.edit().putString("kb_previous", current).apply()
                    }
                    val enabled = (Settings.Secure.getString(cr, Settings.Secure.ENABLED_INPUT_METHODS) ?: "")
                        .split(':').filter { it.isNotBlank() }
                    if (enabled.none { it.substringBefore(';').equals(me, true) || it.substringBefore(';').equals(meLong, true) }) {
                        Settings.Secure.putString(cr, Settings.Secure.ENABLED_INPUT_METHODS, (enabled + me).joinToString(":"))
                    }
                    Settings.Secure.putString(cr, Settings.Secure.DEFAULT_INPUT_METHOD, me)
                } else {
                    val previous = prefs.getString("kb_previous", null)
                    if (!previous.isNullOrEmpty()) Settings.Secure.putString(cr, Settings.Secure.DEFAULT_INPUT_METHOD, previous)
                }
                true
            } catch (e: Exception) {
                false
            }
        }
    }
}
