package com.malwinj.yeetcalculator.widget

import android.text.Editable
import android.text.TextWatcher
import android.widget.EditText

/**
 * Small, event-driven parenthesis helper. It never parses or evaluates the expression.
 * The enabled preference is read only after an actual text edit.
 */
class ParenthesesAutoCompleter private constructor(
    private val editor: EditText,
    private val isEnabled: () -> Boolean
) : TextWatcher {
    private var previousText = ""
    private var changedStart = 0
    private var removedCount = 0
    private var insertedCount = 0
    private var applyingChange = false

    override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) {
        if (applyingChange) return
        previousText = s.toString()
        changedStart = start
        removedCount = count
        insertedCount = after
    }

    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit

    override fun afterTextChanged(editable: Editable) {
        if (applyingChange || !isEnabled()) return
        val start = changedStart.coerceIn(0, previousText.length)
        val cursor = editor.selectionStart
        if (cursor < 0 || editor.selectionStart != editor.selectionEnd) return

        // Backspace over an empty generated pair removes both characters.
        if (removedCount == 1 && insertedCount == 0 &&
            previousText.getOrNull(start) == '(' &&
            previousText.getOrNull(start + 1) == ')' &&
            editable.getOrNull(start) == ')'
        ) {
            applyingChange = true
            editable.delete(start, start + 1)
            editor.setSelection(start.coerceAtMost(editable.length))
            applyingChange = false
            return
        }

        if (removedCount != 0 || insertedCount <= 0) return
        val insertedEnd = (start + insertedCount).coerceAtMost(editable.length)
        val inserted = editable.subSequence(start, insertedEnd).toString()

        // Typing ')' when an automatic ')' is already under the cursor skips over it.
        if (inserted == ")" && previousText.getOrNull(start) == ')' && cursor == start + 1) {
            applyingChange = true
            editable.delete(start, start + 1)
            editor.setSelection((start + 1).coerceAtMost(editable.length))
            applyingChange = false
            return
        }

        // Also catches function-key insertions such as "sin(" and "sqrt(".
        if (inserted.endsWith("(") && cursor == insertedEnd &&
            editable.getOrNull(cursor) != ')'
        ) {
            applyingChange = true
            editable.insert(cursor, ")")
            editor.setSelection(cursor)
            applyingChange = false
        }
    }

    companion object {
        fun attach(editor: EditText, isEnabled: () -> Boolean): ParenthesesAutoCompleter {
            return ParenthesesAutoCompleter(editor, isEnabled).also {
                editor.addTextChangedListener(it)
            }
        }
    }
}
