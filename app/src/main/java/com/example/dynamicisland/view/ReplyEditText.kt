package com.example.dynamicisland.view

import android.content.Context
import android.util.AttributeSet
import android.view.KeyEvent
import android.widget.EditText

/**
 * EditText subclass used inside the Dynamic Island overlay so pressing the system Back key
 * cleanly dismisses the IME keyboard and restores FLAG_NOT_FOCUSABLE on the floating window.
 */
class ReplyEditText @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = android.R.attr.editTextStyle
) : EditText(context, attrs, defStyleAttr) {

    var onImeBackPressed: (() -> Unit)? = null

    override fun onKeyPreIme(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK && event?.action == KeyEvent.ACTION_UP) {
            onImeBackPressed?.invoke()
            return true
        }
        return super.onKeyPreIme(keyCode, event)
    }
}
