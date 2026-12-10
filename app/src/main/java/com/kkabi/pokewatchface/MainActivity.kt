package com.kkabi.pokewatchface

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView

/** 워치에서 앱 목록으로 열었을 때 보이는 안내 화면. */
class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.rgb(10, 14, 26))
            setPadding(28, 28, 28, 28)
        }
        root.addView(TextView(this).apply {
            text = getString(R.string.watch_face_name)
            setTextColor(Color.rgb(255, 246, 224))
            textSize = 17f
            gravity = Gravity.CENTER
        })
        root.addView(TextView(this).apply {
            text = getString(R.string.install_guide)
            setTextColor(Color.rgb(198, 208, 228))
            textSize = 12f
            gravity = Gravity.CENTER
            setPadding(0, 14, 0, 0)
        })
        setContentView(root)
    }
}
