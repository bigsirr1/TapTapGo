package com.nextvm.app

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
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import kotlin.random.Random

class TapGameActivity : ComponentActivity() {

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
        score = savedInstanceState?.getInt(STATE_SCORE, 0) ?: 0
        bestScore = maxOf(bestScore, savedInstanceState?.getInt(STATE_BEST_SCORE, 0) ?: 0)
        savedInstanceState?.getIntegerArrayList(STATE_ENTERED_SEQUENCE)?.let {
            enteredSequence.clear()
            enteredSequence.addAll(it)
        }
        lastTapTime = savedInstanceState?.getLong(STATE_LAST_TAP_TIME, 0L) ?: 0L

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#0D0F1A"))
            val horizontalPadding = dp(24)
            setPadding(horizontalPadding, dp(32), horizontalPadding, dp(32))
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
            gravity = Gravity.CENTER
        }

        val screenWidth = resources.displayMetrics.widthPixels
        val tileMargin = dp(7)
        val horizontalPadding = dp(24)
        val tileSize = (
            (screenWidth - 2 * horizontalPadding - 6 * tileMargin) / 3
        ).coerceAtLeast(dp(48)).coerceAtMost(dp(290))

        for (i in 0 until 9) {
            val tile = FrameLayout(this).apply {
                background = makeTileDrawable(Color.parseColor("#1A1E32"), Color.parseColor("#2E3559"))
                val params = GridLayout.LayoutParams().apply {
                    width = tileSize
                    height = tileSize
                    setMargins(tileMargin, tileMargin, tileMargin, tileMargin)
                }
                layoutParams = params
                setOnClickListener { onTileTapped(i) }
                isFocusable = true
                contentDescription = "Tile ${i + 1}"
            }
            tiles.add(tile)
            grid.addView(tile)
        }

        root.addView(titleText)
        root.addView(scoreRow)
        root.addView(statusText)
        root.addView(grid)
        val scrollView = ScrollView(this).apply {
            isFillViewport = true
            addView(root)
        }
        setContentView(scrollView)

        scoreText.text = "SCORE: $score"
        bestText.text = "BEST: $bestScore"

        val restoredActiveTile = savedInstanceState?.getInt(STATE_ACTIVE_TILE, -1) ?: -1
        isRunning = savedInstanceState?.getBoolean(STATE_IS_RUNNING, false) ?: false
        if (restoredActiveTile in 0..8) {
            activeTileIndex = restoredActiveTile
            val glowColor = neonPalette.random()
            tiles[activeTileIndex].background =
                makeTileDrawable(glowColor, Color.WHITE)
            statusText.text = "Tap the glowing tile to start!"
        } else {
            lightRandomTile()
        }
    }

    private fun onTileTapped(index: Int) {
        animateBounce(tiles[index])
        if (checkSecretSequence(index)) return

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

    private fun checkSecretSequence(index: Int): Boolean {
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
            return true
        }
        return false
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

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_SCORE, score)
        outState.putInt(STATE_BEST_SCORE, bestScore)
        outState.putInt(STATE_ACTIVE_TILE, activeTileIndex)
        outState.putIntegerArrayList(
            STATE_ENTERED_SEQUENCE,
            ArrayList(enteredSequence)
        )
        outState.putLong(STATE_LAST_TAP_TIME, lastTapTime)
        outState.putBoolean(STATE_IS_RUNNING, isRunning)
    }

    override fun onPause() {
        handler.removeCallbacks(gameLoop)
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        if (isRunning) {
            statusText.text = "Keep your streak alive!"
            handler.postDelayed(gameLoop, 750L)
        } else if (activeTileIndex in 0..8) {
            statusText.text = "Tap the glowing tile to start!"
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(gameLoop)
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private companion object {
        const val STATE_SCORE = "tap_game_score"
        const val STATE_BEST_SCORE = "tap_game_best_score"
        const val STATE_ACTIVE_TILE = "tap_game_active_tile"
        const val STATE_ENTERED_SEQUENCE = "tap_game_entered_sequence"
        const val STATE_LAST_TAP_TIME = "tap_game_last_tap_time"
        const val STATE_IS_RUNNING = "tap_game_is_running"
    }
}
