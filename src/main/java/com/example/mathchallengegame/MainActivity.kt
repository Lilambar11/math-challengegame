package com.example.mathchallengegame

import android.os.Bundle
import android.os.CountDownTimer
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import kotlin.random.Random

class MainActivity : AppCompatActivity() {

    private lateinit var playerName: EditText
    private lateinit var startButton: Button
    private lateinit var instructionsButton: Button

    private lateinit var gameLayout: LinearLayout
    private lateinit var statusText: TextView
    private lateinit var questionText: TextView
    private lateinit var answerCards: MutableList<TextView>

    private var score = 0
    private var lives = 3
    private var timeLeft = 60

    private var player = "Player"
    private var difficulty = "Medium"

    private var timer: CountDownTimer? = null
    private var gameOver = false
    private var questionLocked = false

    private var currentQuestion = 0

    private lateinit var questions: List<Question>

    private val preferences by lazy {
        getSharedPreferences("MathChallengeData", MODE_PRIVATE)
    }

    data class Question(
        val text: String,
        val answers: List<Int>,
        val correct: Int
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_main)

        playerName = findViewById(R.id.playerName)
        startButton = findViewById(R.id.startButton)
        instructionsButton = findViewById(R.id.instructionsButton)

        startButton.setOnClickListener {
            player = playerName.text.toString().trim()
                .ifBlank { "Player" }

            showDifficultyDialog()
        }

        instructionsButton.setOnClickListener {
            showInstructions()
        }
    }

    private fun showInstructions() {
        AlertDialog.Builder(this)
            .setTitle("How to Play")
            .setMessage(
                "Welcome to Math Challenge Adventure!\n\n" +
                        "Correct answer: +10 points\n" +
                        "Wrong answer: Lose one life\n" +
                        "You have 3 lives and 60 seconds.\n" +
                        "Choose Easy, Medium, or Hard.\n" +
                        "Try to beat your highest score!"
            )
            .setPositiveButton("Got it", null)
            .show()
    }

    private fun showDifficultyDialog() {
        val levels = arrayOf("Easy", "Medium", "Hard")

        AlertDialog.Builder(this)
            .setTitle("Choose Difficulty")
            .setItems(levels) { _, position ->
                difficulty = levels[position]
                startGame()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun startGame() {
        timer?.cancel()

        score = 0
        lives = 3
        timeLeft = 60
        currentQuestion = 0

        gameOver = false
        questionLocked = false

        questions = List(100) {
            generateQuestion()
        }

        createGameScreen()
        loadQuestion()
        updateStatus()

        gameLayout.post {
            if (!gameOver) startTimer()
        }
    }

    private fun generateQuestion(): Question {

        val maxNumber = when (difficulty) {
            "Easy" -> 10
            "Medium" -> 25
            else -> 50
        }

        val a = Random.nextInt(1, maxNumber + 1)
        val b = Random.nextInt(1, maxNumber + 1)

        val operation = when (difficulty) {
            "Easy" -> listOf("+", "-").random()
            else -> listOf("+", "-", "*").random()
        }

        val correct = when (operation) {
            "+" -> a + b
            "-" -> a - b
            "*" -> a * b
            else -> a + b
        }

        val options = mutableSetOf(correct)

        while (options.size < 4) {
            val difference = Random.nextInt(1, 11)

            val wrong = correct +
                    if (Random.nextBoolean()) difference
                    else -difference

            options.add(wrong)
        }

        return Question(
            "$a $operation $b = ?",
            options.shuffled(),
            correct
        )
    }

    private fun createGameScreen() {

        gameLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(25, 25, 25, 25)
            setBackgroundColor(Color.rgb(16, 24, 39))
        }

        statusText = TextView(this).apply {
            textSize = 17f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(8, 15, 8, 20)
        }

        questionText = TextView(this).apply {
            textSize = 32f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(8, 20, 8, 25)
            setTypeface(null, Typeface.BOLD)
        }

        gameLayout.addView(statusText)
        gameLayout.addView(questionText)

        answerCards = mutableListOf()

        repeat(4) {

            val card = TextView(this).apply {

                text = "0"
                textSize = 22f

                setTextColor(Color.WHITE)

                gravity = Gravity.CENTER

                setTypeface(null, Typeface.BOLD)

                background = createAnswerBackground(
                    Color.rgb(0, 145, 210)
                )

                isClickable = true
                isFocusable = true

                minHeight = 65
            }

            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                65
            )

            params.setMargins(0, 8, 0, 8)

            gameLayout.addView(card, params)

            answerCards.add(card)
        }

        setContentView(gameLayout)
    }

    private fun createAnswerBackground(color: Int): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = 14f
        }
    }

    private fun updateStatus() {
        statusText.text =
            "$player\n" +
                    "Difficulty: $difficulty\n" +
                    "Score: $score | Lives: $lives | Time: ${timeLeft}s"
    }

    private fun loadQuestion() {

        if (gameOver) return

        if (currentQuestion >= questions.size) {
            questions = List(100) {
                generateQuestion()
            }
            currentQuestion = 0
        }

        questionLocked = false

        val question = questions[currentQuestion]

        questionText.text = question.text

        updateStatus()

        answerCards.forEachIndexed { index, card ->

            val answer = question.answers[index]

            card.text = answer.toString()

            // Explicitly set visible white text.
            card.setTextColor(Color.WHITE)
            card.textSize = 22f
            card.setTypeface(null, Typeface.BOLD)
            card.gravity = Gravity.CENTER

            card.background = createAnswerBackground(
                Color.rgb(0, 145, 210)
            )

            card.visibility = View.VISIBLE
            card.isEnabled = true

            card.setOnClickListener {

                if (gameOver || questionLocked) {
                    return@setOnClickListener
                }

                questionLocked = true

                answerCards.forEach {
                    it.isEnabled = false
                }

                checkAnswer(answer, question.correct)
            }
        }
    }

    private fun checkAnswer(selected: Int, correct: Int) {

        if (selected == correct) {

            score += 10

            Toast.makeText(
                this,
                "Correct! +10 Points",
                Toast.LENGTH_SHORT
            ).show()

        } else {

            lives--

            Toast.makeText(
                this,
                "Wrong answer! Correct answer: $correct",
                Toast.LENGTH_SHORT
            ).show()
        }

        currentQuestion++

        updateStatus()

        if (lives <= 0) {
            endGame()
            return
        }

        gameLayout.postDelayed({

            if (!gameOver) {
                loadQuestion()
            }

        }, 600)
    }

    private fun startTimer() {

        timer?.cancel()

        timeLeft = 60
        updateStatus()

        timer = object : CountDownTimer(60000, 1000) {

            override fun onTick(millisUntilFinished: Long) {

                if (gameOver) return

                timeLeft =
                    (millisUntilFinished / 1000).toInt()

                updateStatus()
            }

            override fun onFinish() {

                timeLeft = 0

                if (!gameOver) {
                    updateStatus()
                    endGame()
                }
            }

        }.start()
    }

    private fun endGame() {

        if (gameOver) return

        gameOver = true
        timer?.cancel()

        val highestScore = preferences.getInt(
            "highestScore", 0
        )

        val newRecord = score > highestScore

        if (newRecord) {
            preferences.edit()
                .putInt("highestScore", score)
                .putString("highestPlayer", player)
                .apply()
        }

        val finalMessage =
            "$player, your final score is $score!\n\n" +
                    if (newRecord) {
                        "Congratulations! New highest score!"
                    } else {
                        "Highest score: ${maxOf(score, highestScore)}"
                    }

        AlertDialog.Builder(this)
            .setTitle("Game Over!")
            .setMessage(finalMessage)
            .setCancelable(false)

            .setPositiveButton("Play Again") { _, _ ->
                showDifficultyDialog()
            }

            .setNegativeButton("Home") { _, _ ->
                recreate()
            }

            .setNeutralButton("Leaderboard") { _, _ ->
                showLeaderboard()
            }

            .show()
    }

    private fun showLeaderboard() {

        val highestScore = preferences.getInt(
            "highestScore", 0
        )

        val highestPlayer = preferences.getString(
            "highestPlayer", "No player yet"
        )

        AlertDialog.Builder(this)
            .setTitle("🏆 Leaderboard")
            .setMessage(
                "Highest Score\n\n" +
                        "Player: $highestPlayer\n" +
                        "Score: $highestScore"
            )
            .setPositiveButton("Play Again") { _, _ ->
                showDifficultyDialog()
            }
            .setNegativeButton("Close", null)
            .show()
    }

    override fun onDestroy() {
        timer?.cancel()
        super.onDestroy()
    }
}