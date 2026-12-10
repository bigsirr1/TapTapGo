package com.nextvm.secondspace // <-- Match the exact package name in your existing MainActivity.kt

import android.animation.ObjectAnimator
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import kotlin.random.Random

class TapGameActivity : AppCompatActivity() {

    private lateinit var scoreText: TextView
    private lateinit var bestText: TextView
    private lateinit var statusText: TextView
    private val tiles = mutableListOf<FrameLayout>()

    private var score = 0
    private var bestScore = 0
    private var activeTileIndex = -1
    private var isRunning = false

    // 0-based grid indices:
    // 0 1 2  ->  1 2 3
    // 3 4 5  ->  4 5 6
    // 6 7 8  ->  7 8 9
    // Current secret code: 7 -> 5 -> 3 -> 9 -> 1
    private val secretSequence = listOf(6, 4, 2, 8, 0)
    private val enteredSequence = mutableListOf<Int>()
    private var lastTapTime = 0L

    private val handler = Handler(Looper.getMainLooper())
    private val neonPalette = listOf(
        Color.parseColor("#FF2A85"), // Neon Pink
        Color.parseColor("#00F5D4"), // Electric Cyan
        Color.parseColor("#FEE440"), // Cyber Yellow
        Color.parseColor("#9B5DE5"), // Vivid Purple
        Color.parseColor("#00BBF9"), // Sky Neon
        Color.parseColor("#FF6B35")  // Sunset Orange
    )

    private val gameLoop = object : Runnable {
        override fun run() {
            if (!isRunning) return
            lightRandomTile()
            val delay = (850L - (score * 12L)).coerceAtLeast(360L)
            handler.postDelayed(this, delay)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("tap_game_prefs", MODE_PRIVATE)
        bestScore = prefs.getInt("best_score", 0)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#0D0F1A"))
            setPadding(48, 64, 48, 64)
        }

        val titleText = TextView(this).apply {
            text = "CHROMA TAP 3×3"
            textSize = 26f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            letterSpacing = 0.08f
            gravity = Gravity.CENTER
        }

        val scoreRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 12)
        }

        scoreText = TextView(this).apply {
            text = "SCORE: 0"
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#00F5D4"))
            setPadding(0, 0, 48, 0)
        }

        bestText = TextView(this).apply {
            text = "BEST: $bestScore"
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#FEE440"))
        }

        scoreRow.addView(scoreText)
        scoreRow.addView(bestText)

        statusText = TextView(this).apply {
            text = "Tap the glowing tile to start!"
            textSize = 14f
            setTextColor(Color.parseColor("#94A3B8"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 48)
        }

        val grid = GridLayout(this).apply {
            rowCount = 3
            columnCount = 3
            alignmentMode = GridLayout.ALIGN_BOUNDS
        }

        val screenWidth = resources.displayMetrics.widthPixels
        val tileSize = ((screenWidth - 160) / 3).coerceAtMost(290)

        for (i in 0 until 9) {
            val tile = FrameLayout(this).apply {
                background = makeTileDrawable(Color.parseColor("#1A1E32"), Color.parseColor("#2E3559"))
                val params = GridLayout.LayoutParams().apply {
                    width = tileSize
                    height = tileSize
                    setMargins(14, 14, 14, 14)
                }
                layoutParams = params
                setOnClickListener { onTileTapped(i) }
            }
            tiles.add(tile)
            grid.addView(tile)
        }

        root.addView(titleText)
        root.addView(scoreRow)
        root.addView(statusText)
        root.addView(grid)
        setContentView(root)

        lightRandomTile()
    }

    private fun onTileTapped(index: Int) {
        animateBounce(tiles[index])
        checkSecretSequence(index)

        if (index == activeTileIndex) {
            if (!isRunning) {
                isRunning = true
                statusText.text = "Keep your streak alive!"
                handler.postDelayed(gameLoop, 750L)
            }
            score++
            scoreText.text = "SCORE: $score"
            if (score > bestScore) {
                bestScore = score
                bestText.text = "BEST: $bestScore"
                getSharedPreferences("tap_game_prefs", MODE_PRIVATE)
                    .edit().putInt("best_score", bestScore).apply()
            }
            handler.removeCallbacks(gameLoop)
            lightRandomTile()
            val nextDelay = (850L - (score * 12L)).coerceAtLeast(360L)
            handler.postDelayed(gameLoop, nextDelay)
        } else if (isRunning) {
            // Missed the glowing tile -> reset score cleanly like a real arcade game
            isRunning = false
            handler.removeCallbacks(gameLoop)
            statusText.text = "Missed! Tap the glowing tile to retry"
            score = 0
            scoreText.text = "SCORE: 0"
            lightRandomTile()
        }
    }

    private fun checkSecretSequence(index: Int) {
        val now = System.currentTimeMillis()
        if (now - lastTapTime > 2500L) {
            enteredSequence.clear()
        }
        lastTapTime = now
        enteredSequence.add(index)

        if (enteredSequence.size > secretSequence.size) {
            enteredSequence.removeAt(0)
        }

        if (enteredSequence == secretSequence) {
            enteredSequence.clear()
            isRunning = false
            handler.removeCallbacks(gameLoop)
            openHiddenSpace()
        }
    }

    private fun openHiddenSpace() {
        // Launches the real SecondSpace main screen
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        }
        startActivity(intent)
        finish()
    }

    private fun lightRandomTile() {
        if (activeTileIndex in 0..8) {
            tiles[activeTileIndex].background =
                makeTileDrawable(Color.parseColor("#1A1E32"), Color.parseColor("#2E3559"))
        }
        var next = Random.nextInt(9)
        while (next == activeTileIndex) {
            next = Random.nextInt(9)
        }
        activeTileIndex = next
        val glowColor = neonPalette.random()
        tiles[activeTileIndex].background = makeTileDrawable(glowColor, Color.WHITE)
        animateBounce(tiles[activeTileIndex])
    }

    private fun makeTileDrawable(fillColor: Int, strokeColor: Int): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 36f
            setColor(fillColor)
            setStroke(4, strokeColor)
        }
    }

    private fun animateBounce(view: View) {
        ObjectAnimator.ofFloat(view, "scaleX", 0.92f, 1.0f).apply {
            duration = 160
            interpolator = OvershootInterpolator()
            start()
        }
        ObjectAnimator.ofFloat(view, "scaleY", 0.92f, 1.0f).apply {
            duration = 160
            interpolator = OvershootInterpolator()
            start()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(gameLoop)
    }
}
