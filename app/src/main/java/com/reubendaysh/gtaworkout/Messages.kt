package com.reubendaysh.gtaworkout

// ---- Notification messages. One is picked at random each time. ----
// Add, remove or reword lines freely. {workout} becomes "strength" or "cardio".
object Messages {
    val opened = listOf(
        "Time for your {workout} workout.",
        "A fresh {workout} window is ready.",
        "Let's get some {workout} in."
    )
    val reminder = listOf( // 24 hours left
        "Don't forget your {workout} workout.",
        "Your {workout} workout is waiting.",
        "Got time for some {workout} today?"
    )
    val closing = listOf( // 12 hours left
        "There's still time to train.",
        "Your {workout} window is closing.",
        "Now's a good time to get it done."
    )
    val lastChance = listOf( // 6 hours left
        "Your window is about to close.",
        "Last call for {workout}.",
        "Finish your {workout} workout to keep your progress."
    )
    val expired = listOf(
        "Some progress was lost.",
        "That one got away. Go again next window.",
        "Your {workout} progress slipped a bit."
    )
}
