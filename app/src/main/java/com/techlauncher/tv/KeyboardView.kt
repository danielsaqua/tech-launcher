package com.techlauncher.tv

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.SystemClock
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.inputmethod.EditorInfo

enum class KbType { CHAR, NUM, MODE, SHIFT, SPACE, DELETE, CLEAR, ENTER, TEXT, RECENT, VARIANT }

class KbItem(
    val type: KbType,
    var label: String,
    val value: String = "",
    val variants: String = "",
    val row: Int = 0,
) {
    val rect = RectF()
}

/**
 * Teclado desenhado à mão (rápido) e navegado pelo controle remoto.
 * Linhas para navegação: 0 = modos, 1 = recentes, 2..5 = teclas (letras + numérico).
 */
@SuppressLint("ViewConstructor")
class KeyboardView(private val service: TvKeyboardService) : View(service) {

    private val sets = mapOf(
        "abc" to listOf("qwertyuiop", "asdfghjklç", "zxcvbnm,.?"),
        "sym" to listOf("@#$%&*-+()", "/:;!'\"=_~€", "[]{}<>|\\^`"),
        "acc" to listOf("áàâãéêíóôõ", "úüçñÁÉÍÓÚÇ", "ºª¿¡«»…·•°"),
    )
    private val variantsOf = mapOf(
        'a' to "áàâãä", 'e' to "éêèë", 'i' to "íîìï", 'o' to "óôõòö", 'u' to "úüùû", 'c' to "ç", 'n' to "ñ",
    )

    private var mode = "abc"
    private var shift = false
    private var items = listOf<KbItem>()
    private var focus = 0
    private var popup = listOf<KbItem>()
    private var popupFocus = 0
    private var before = ""
    private var after = ""
    private var hint = ""
    private var password = false
    private var enterLabel = "OK ✓"
    private var recents = listOf<String>()

    // animação do foco (0 → 1)
    private var focusAnim = 1f
    private val animator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 170
        interpolator = DecelerateInterpolator(1.6f)
        addUpdateListener { focusAnim = it.animatedValue as Float; invalidate() }
    }

    private var s = 1f
    private val previewRect = RectF()
    private var recentsLabelX = 0f
    private var recentsY = 0f
    private var hintY = 0f

    // ---------------------------------------------------------------- pincéis
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt()
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    private val panelPaint = Paint()

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        setMeasuredDimension(w, (w / 1920f * 640f).toInt())
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        s = w / 1920f
        panelPaint.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            0xC83C220F.toInt(), 0xF0190E06.toInt(), Shader.TileMode.CLAMP,
        )
        build()
    }

    // ---------------------------------------------------------------- montagem

    fun onStart(info: EditorInfo) {
        val cls = info.inputType and InputType.TYPE_MASK_CLASS
        val variation = info.inputType and InputType.TYPE_MASK_VARIATION
        password = (cls == InputType.TYPE_CLASS_TEXT && (
            variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
            )) || (cls == InputType.TYPE_CLASS_NUMBER && variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD)
        hint = info.hintText?.toString() ?: ""
        enterLabel = when (info.imeOptions and EditorInfo.IME_MASK_ACTION) {
            EditorInfo.IME_ACTION_SEARCH -> "Buscar ✓"
            EditorInfo.IME_ACTION_GO -> "Ir ✓"
            EditorInfo.IME_ACTION_SEND -> "Enviar ✓"
            EditorInfo.IME_ACTION_NEXT -> "Próximo ›"
            EditorInfo.IME_ACTION_DONE -> "Concluído ✓"
            else -> "OK ✓"
        }
        recents = service.recents()
        mode = "abc"
        shift = false
        popup = emptyList()
        build()
        val numeric = cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE
        focus = if (numeric) items.indexOfFirst { it.type == KbType.NUM }.coerceAtLeast(0)
        else items.indexOfFirst { it.type == KbType.CHAR }.coerceAtLeast(0)
        refreshText()
        animateFocus()
    }

    fun refreshText() {
        val ic = service.currentInputConnection
        before = ic?.getTextBeforeCursor(80, 0)?.toString() ?: ""
        after = ic?.getTextAfterCursor(40, 0)?.toString() ?: ""
        invalidate()
    }

    private fun build() {
        if (width == 0) return
        val oldFocusItem = items.getOrNull(focus)
        val list = ArrayList<KbItem>()
        val padX = 96 * s
        var y = 24 * s

        // linha 0: campo de texto + modos
        val modeW = 130 * s
        val gap = 13 * s
        val modesX = width - padX - modeW * 3 - gap * 2
        previewRect.set(padX, y, modesX - 20 * s, y + 76 * s)
        listOf("abc" to "ABC", "sym" to "#+=", "acc" to "Ááç").forEachIndexed { i, (m, label) ->
            val it = KbItem(KbType.MODE, label, m, row = 0)
            val x = modesX + i * (modeW + gap)
            it.rect.set(x, y, x + modeW, y + 76 * s)
            list += it
        }
        y += 76 * s + 16 * s

        // linha 1: recentes
        text.textSize = 23 * s
        recentsLabelX = padX
        recentsY = y
        var x = padX + text.measureText("Recentes:") + 20 * s
        for (r in recents) {
            val w = text.measureText(r) + 48 * s
            if (x + w > width - padX) break
            val it = KbItem(KbType.RECENT, r, r, row = 1)
            it.rect.set(x, y, x + w, y + 50 * s)
            list += it
            x += w + 12 * s
        }
        y += 50 * s + 18 * s

        // linhas 2..5: letras / símbolos + numérico
        val keyW = 120 * s
        val keyH = 86 * s
        val lettersW = keyW * 10 + gap * 9
        val numW = 104 * s
        val padW = numW * 3 + gap * 2
        val startX = (width - (lettersW + 28 * s + padW)) / 2f
        val numX = startX + lettersW + 28 * s
        val rows = sets.getValue(mode)
        for (r in 0 until 3) {
            val line = rows[r]
            val ry = y + r * (keyH + gap)
            line.forEachIndexed { c, ch ->
                val label = if (mode == "abc" && shift) ch.uppercaseChar().toString() else ch.toString()
                val vars = if (mode == "abc") variantsOf[ch] ?: "" else ""
                val it = KbItem(KbType.CHAR, label, label, vars, row = 2 + r)
                val kx = startX + c * (keyW + gap)
                it.rect.set(kx, ry, kx + keyW, ry + keyH)
                list += it
            }
        }
        // linha de atalhos
        val ry = y + 3 * (keyH + gap)
        val special = listOf(
            KbItem(KbType.SHIFT, if (shift) "⇧ ABC" else "⇧ abc", row = 5) to 160,
            KbItem(KbType.TEXT, "@", "@", row = 5) to 96,
            KbItem(KbType.TEXT, ".com", ".com", row = 5) to 130,
            KbItem(KbType.SPACE, "Espaço", " ", row = 5) to 330,
            KbItem(KbType.DELETE, "⌫ Apagar", row = 5) to 180,
            KbItem(KbType.CLEAR, "Limpar", row = 5) to 136,
            KbItem(KbType.ENTER, enterLabel, row = 5) to 190,
        )
        var sx = startX
        for ((it, w) in special) {
            it.rect.set(sx, ry, sx + w * s, ry + keyH)
            list += it
            sx += w * s + gap
        }
        // numérico
        val digits = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "-", "0", ".")
        digits.forEachIndexed { i, d ->
            val r = i / 3
            val c = i % 3
            val it = KbItem(KbType.NUM, d, d, row = 2 + r)
            val kx = numX + c * (numW + gap)
            val ky = y + r * (keyH + gap)
            it.rect.set(kx, ky, kx + numW, ky + keyH)
            list += it
        }
        hintY = y + 4 * keyH + 3 * gap + 40 * s

        items = list
        // mantém o foco no mesmo lugar ao trocar de modo/maiúsculas
        if (oldFocusItem != null) {
            val same = items.indexOfFirst {
                it.row == oldFocusItem.row && kotlin.math.abs(it.rect.centerX() - oldFocusItem.rect.centerX()) < 2f
            }
            if (same >= 0) focus = same
        }
        focus = focus.coerceIn(0, (items.size - 1).coerceAtLeast(0))
        invalidate()
    }

    // ---------------------------------------------------------------- navegação

    private fun rowItems(row: Int) = items.filter { it.row == row }.sortedBy { it.rect.left }

    private fun move(dx: Int, dy: Int) {
        if (popup.isNotEmpty()) {
            if (dx != 0) {
                popupFocus = (popupFocus + dx).mod(popup.size)
                animateFocus()
            } else {
                popup = emptyList()
                invalidate()
            }
            return
        }
        val cur = items.getOrNull(focus) ?: return
        if (dx != 0) {
            // ◀ ▶ dão a volta na linha
            val row = rowItems(cur.row)
            val i = row.indexOf(cur)
            val next = row[(i + dx).mod(row.size)]
            focus = items.indexOf(next)
        } else {
            var r = cur.row + dy
            while (r in 0..5 && rowItems(r).isEmpty()) r += dy
            if (r !in 0..5) return
            val target = rowItems(r).minByOrNull { kotlin.math.abs(it.rect.centerX() - cur.rect.centerX()) } ?: return
            focus = items.indexOf(target)
        }
        animateFocus()
    }

    private fun animateFocus() {
        animator.cancel()
        focusAnim = 0f
        animator.start()
    }

    // ---------------------------------------------------------------- teclas do controle

    private var okDownAt = 0L
    private var okLongDone = false

    fun onRemoteKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> { move(-1, 0); return true }
            KeyEvent.KEYCODE_DPAD_RIGHT -> { move(1, 0); return true }
            KeyEvent.KEYCODE_DPAD_UP -> { move(0, -1); return true }
            KeyEvent.KEYCODE_DPAD_DOWN -> { move(0, 1); return true }
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                if (event.repeatCount == 0) {
                    okDownAt = SystemClock.uptimeMillis()
                    okLongDone = false
                    return true
                }
                val cur = items.getOrNull(focus)
                // segurar no Apagar: apaga sem parar
                if (popup.isEmpty() && cur?.type == KbType.DELETE) {
                    if (event.repeatCount % 2 == 0) service.deleteOne()
                    okLongDone = true
                    refreshText()
                    return true
                }
                // segurar numa letra com acentos: abre as variações
                if (!okLongDone && popup.isEmpty() && cur != null && cur.variants.isNotEmpty() &&
                    SystemClock.uptimeMillis() - okDownAt > 450
                ) {
                    okLongDone = true
                    openPopup(cur)
                }
                return true
            }
            KeyEvent.KEYCODE_BACK -> {
                if (popup.isNotEmpty()) {
                    popup = emptyList()
                    invalidate()
                    return true
                }
                return false
            }
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                service.commit(" "); refreshText(); return true
            }
            KeyEvent.KEYCODE_MEDIA_REWIND -> { service.moveCursor(-1); return true }
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> { service.moveCursor(1); return true }
            in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> {
                service.commit(('0' + (keyCode - KeyEvent.KEYCODE_0)).toString()); refreshText(); return true
            }
            KeyEvent.KEYCODE_DEL -> { service.deleteOne(); refreshText(); return true }
        }
        return false
    }

    fun onRemoteKeyUp(keyCode: Int): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> return true
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                if (!okLongDone) press()
                okLongDone = false
                return true
            }
        }
        return false
    }

    private fun openPopup(key: KbItem) {
        val vs = key.variants.map { c ->
            val l = if (shift) c.uppercaseChar().toString() else c.toString()
            KbItem(KbType.VARIANT, l, l)
        }
        val size = 76 * s
        val gap = 8 * s
        val total = vs.size * size + (vs.size - 1) * gap
        var x = (key.rect.centerX() - total / 2f).coerceIn(12 * s, width - total - 12 * s)
        val y = key.rect.top - size - 26 * s
        for (v in vs) {
            v.rect.set(x, y, x + size, y + size)
            x += size + gap
        }
        popup = vs
        popupFocus = 0
        animateFocus()
    }

    private fun press() {
        if (popup.isNotEmpty()) {
            val v = popup[popupFocus]
            service.commit(v.value)
            popup = emptyList()
            afterType()
            return
        }
        val it = items.getOrNull(focus) ?: return
        when (it.type) {
            KbType.CHAR, KbType.NUM, KbType.TEXT, KbType.SPACE -> { service.commit(it.value); afterType() }
            KbType.MODE -> { mode = it.value; shift = false; build() }
            KbType.SHIFT -> { shift = !shift; build() }
            KbType.DELETE -> service.deleteOne()
            KbType.CLEAR -> service.clearAll()
            KbType.ENTER -> service.enter(password)
            KbType.RECENT -> service.replaceAll(it.value)
            KbType.VARIANT -> Unit
        }
        refreshText()
        animateFocus()
    }

    /** Depois de digitar uma letra, o ⇧ volta para minúsculas. */
    private fun afterType() {
        if (shift && mode == "abc") {
            shift = false
            build()
        }
    }

    // ---------------------------------------------------------------- desenho

    override fun onDraw(canvas: Canvas) {
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), panelPaint)
        stroke.color = 0x8CFFD6A0.toInt()
        stroke.strokeWidth = 2 * s
        canvas.drawLine(0f, 1f, width.toFloat(), 1f, stroke)

        drawPreview(canvas)

        // "Recentes:"
        if (items.any { it.type == KbType.RECENT }) {
            text.textSize = 23 * s
            text.color = 0xE6FFD9A3.toInt()
            text.textAlign = Paint.Align.LEFT
            canvas.drawText("Recentes:", recentsLabelX, recentsY + 33 * s, text)
            text.textAlign = Paint.Align.CENTER
        }

        // separador do numérico
        items.firstOrNull { it.type == KbType.NUM }?.let { first ->
            stroke.color = 0x4DFFD6A0.toInt()
            stroke.strokeWidth = 1.5f * s
            val lx = first.rect.left - 14 * s
            canvas.drawLine(lx, first.rect.top, lx, first.rect.top + 4 * 86 * s + 3 * 13 * s, stroke)
        }

        val focused = if (popup.isEmpty()) items.getOrNull(focus) else null
        for (it in items) if (it !== focused) drawKey(canvas, it, false, 0f)
        if (focused != null) drawKey(canvas, focused, true, focusAnim)

        if (popup.isNotEmpty()) drawPopup(canvas)

        // dicas
        text.textSize = 21 * s
        text.color = 0xC7FFE6C8.toInt()
        canvas.drawText(
            "Segure OK: acentos     ◀ ▶ dão a volta     ⏯ espaço · ⏪ ⏩ cursor     Voltar: fechar",
            width / 2f, hintY, text,
        )
    }

    private fun drawPreview(canvas: Canvas) {
        val r = previewRect
        fill.color = 0x1FFFF0DC
        canvas.drawRoundRect(r, 24 * s, 24 * s, fill)
        stroke.color = 0x8CFFD6A0.toInt()
        stroke.strokeWidth = 2 * s
        canvas.drawRoundRect(r, 24 * s, 24 * s, stroke)

        text.textSize = 36 * s
        text.textAlign = Paint.Align.LEFT
        val left = r.left + 30 * s
        val maxW = r.width() - 60 * s
        val baseY = r.centerY() + 13 * s
        val b = if (password) "•".repeat(before.length) else before
        val a = if (password) "•".repeat(after.length) else after
        if (b.isEmpty() && a.isEmpty()) {
            text.color = 0x80FFFFFF.toInt()
            canvas.drawText(hint.ifEmpty { "Digite aqui…" }, left + 14 * s, baseY, text)
            fill.color = 0xFFFFC46B.toInt()
            canvas.drawRoundRect(left, r.centerY() - 23 * s, left + 3 * s, r.centerY() + 23 * s, 2 * s, 2 * s, fill)
        } else {
            // mostra o fim do texto antes do cursor, se não couber
            var shown = b
            while (shown.isNotEmpty() && text.measureText(shown) > maxW * 0.8f) shown = shown.substring(1)
            text.color = 0xFFFFFFFF.toInt()
            canvas.drawText(shown, left, baseY, text)
            val cx = left + text.measureText(shown) + 3 * s
            fill.color = 0xFFFFC46B.toInt()
            canvas.drawRoundRect(cx, r.centerY() - 23 * s, cx + 3 * s, r.centerY() + 23 * s, 2 * s, 2 * s, fill)
            var rest = a
            while (rest.isNotEmpty() && cx + 8 * s + text.measureText(rest) > left + maxW) rest = rest.dropLast(1)
            text.color = 0xB3FFFFFF.toInt()
            canvas.drawText(rest, cx + 8 * s, baseY, text)
        }
        text.textAlign = Paint.Align.CENTER
    }

    private fun drawKey(canvas: Canvas, it: KbItem, focused: Boolean, anim: Float) {
        val r = RectF(it.rect)
        val radius = when (it.type) {
            KbType.RECENT -> r.height() / 2f
            else -> 20 * s
        }
        canvas.save()
        if (focused) {
            val sc = 1f + 0.1f * anim
            canvas.scale(sc, sc, r.centerX(), r.centerY())
            // brilho
            for (i in 1..4) {
                val inf = 12 * s * i / 4f
                stroke.color = (((0.22f * anim * (1f - i / 5f)) * 255).toInt() shl 24) or 0xFFAA3C
                stroke.strokeWidth = 3 * s + 1
                canvas.drawRoundRect(
                    r.left - inf, r.top - inf, r.right + inf, r.bottom + inf, radius + inf, radius + inf, stroke,
                )
            }
        }
        val activeMode = it.type == KbType.MODE && it.value == mode
        fill.color = when {
            focused -> 0x8CFFC46B.toInt()
            activeMode -> 0xFFFFC46B.toInt()
            it.type == KbType.ENTER || (it.type == KbType.SHIFT && shift) -> 0x38FFC46B
            it.type == KbType.NUM -> 0x29FFC46B
            it.type == KbType.RECENT -> 0x1AFFF0DC
            else -> 0x1CFFF0DC
        }
        canvas.drawRoundRect(r, radius, radius, fill)
        stroke.color = if (focused) 0xFFFFC46B.toInt() else 0x59FFD6A0
        stroke.strokeWidth = if (focused) 3 * s else 1.5f * s
        canvas.drawRoundRect(r, radius, radius, stroke)

        text.color = if (activeMode && !focused) 0xFF24140A.toInt() else 0xFFFFFFFF.toInt()
        text.textSize = when {
            it.type == KbType.RECENT -> 24 * s
            it.type == KbType.MODE -> 30 * s
            it.type == KbType.NUM -> 40 * s
            it.label.length > 2 -> 27 * s
            else -> 38 * s
        }
        canvas.drawText(it.label, r.centerX(), r.centerY() - (text.descent() + text.ascent()) / 2f, text)

        // pontinho indicando que a tecla tem acentos
        if (it.variants.isNotEmpty()) {
            fill.color = 0x99FFD9A3.toInt()
            canvas.drawCircle(r.right - 14 * s, r.top + 14 * s, 3.5f * s, fill)
        }
        canvas.restore()
    }

    private fun drawPopup(canvas: Canvas) {
        val first = popup.first().rect
        val last = popup.last().rect
        val box = RectF(first.left - 12 * s, first.top - 12 * s, last.right + 12 * s, last.bottom + 12 * s)
        fill.color = 0xF528160A.toInt()
        canvas.drawRoundRect(box, 22 * s, 22 * s, fill)
        stroke.color = 0xFFFFC46B.toInt()
        stroke.strokeWidth = 2.5f * s
        canvas.drawRoundRect(box, 22 * s, 22 * s, stroke)
        popup.forEachIndexed { i, v ->
            drawKey(canvas, v, i == popupFocus, if (i == popupFocus) focusAnim else 0f)
        }
    }
}
