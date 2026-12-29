package com.reubendaysh.gtaworkout

// ---- Every exercise. Edit the wording freely. ----
// name and muscles show on the checklist. info shows when you hold it.
class Exercise(val name: String, val muscles: String, val info: String) {
    val label get() = if (muscles.isEmpty()) name else "$name ($muscles)"
}

private fun info(what: String, how: String, helps: String) =
    "What: $what\n\nHow: $how\n\nHelps: $helps"

object Exercises {
    val pushUps = Exercise("Push-ups", "chest, triceps", info(
        "Pushing your body up from the floor.",
        "Hands a bit wider than your shoulders, body in a straight line. Lower your chest towards the floor, then push up. On your knees or against a bench is fine.",
        "Pushing strength. Also works the front of your shoulders and your core."))
    val press = Exercise("Dumbbell overhead press", "shoulders, triceps", info(
        "Pressing weights from your shoulders to above your head.",
        "Sit or stand tall, stomach tight. Press up until your arms are straight, then lower slowly. Don't arch your back.",
        "Stronger shoulders and easier lifting of things overhead."))
    val rows = Exercise("Dumbbell rows", "upper back, lats", info(
        "Pulling a weight up towards your body while bent over.",
        "Rest one hand on a bench or chair, back flat. Pull the weight to your hip, then lower slowly. Do both sides.",
        "Pulling strength, which balances out all the pushing."))
    val deadlifts = Exercise("Deadlifts", "hamstrings, glutes, lower back", info(
        "Lifting a weight from low down to standing by moving at the hips.",
        "Feet hip width, weights close to your legs, back flat. Push your hips back to lower, then drive them forward to stand. Start light and check a form video.",
        "Safer, stronger lifting in everyday life."))
    val curls = Exercise("Dumbbell curls", "biceps", info(
        "Bending your elbows to lift weights.",
        "Elbows by your sides, curl up, lower slowly. Don't swing.",
        "Arm strength for carrying and pulling."))
    val extensions = Exercise("Overhead extensions", "triceps", info(
        "Straightening your arms with a weight behind your head.",
        "Hold one dumbbell overhead with both hands. Bend your elbows to lower it behind your head, then straighten. Keep elbows pointing forward.",
        "Triceps, the back of your upper arm, which helps all pushing."))
    val squats = Exercise("Bodyweight squats", "quads, glutes", info(
        "Sitting down and standing up without a chair.",
        "Feet about shoulder width. Push your hips back and bend your knees, chest up, heels down. Go as low as is comfortable, then stand.",
        "Leg strength using both legs together. Also works your inner thighs."))
    val goblet = Exercise("Goblet squats", "quads, glutes, core", info(
        "A squat holding one weight at your chest. A step up from bodyweight squats.",
        "Hold a dumbbell upright against your chest with both hands, then squat as normal.",
        "The extra load builds more strength, and your core and upper back work to keep you upright."))
    val lunges = Exercise("Bodyweight lunges", "quads, glutes, balance", info(
        "Stepping out and lowering on one leg at a time.",
        "Take a long step forward, lower until both knees are bent, then push back. Keep your front heel down. Do both sides.",
        "Trains balance and side hips, and evens out a weaker leg."))
    val weightedLunges = Exercise("Weighted lunges", "quads, glutes, balance", info(
        "Lunges holding weights. A step up from bodyweight lunges.",
        "Hold a dumbbell in each hand by your sides and lunge as normal.",
        "The extra load builds more strength and works your grip."))
    val calfRaises = Exercise("Calf raises", "calves", info(
        "Rising onto your toes.",
        "Stand tall, lift your heels as high as you can, pause, lower slowly. Hold a wall for balance.",
        "Stronger lower legs and ankles for walking and running."))
    val sitUps = Exercise("Sit-ups", "abs, hip flexors", info(
        "Sitting all the way up from lying down.",
        "Knees bent, feet on the floor. Curl up to sitting without pulling on your neck, then lower with control.",
        "Core strength for getting up and bending."))
    val plank = Exercise("Plank", "whole core", info(
        "Holding your body still and straight.",
        "Rest on your forearms and toes, stomach and glutes tight. Don't let your hips sag. Hold 20 to 30 seconds.",
        "Keeps your trunk steady and supports your back."))
    val crunches = Exercise("Crunches", "abs", info(
        "A short sit-up where only your shoulders lift.",
        "Knees bent, lower back on the floor. Lift your shoulder blades, pause, lower.",
        "Targets your abs with less use of the hips than sit-ups."))

    private val walking = info(
        "Ten minutes of brisk walking.",
        "Fast enough to breathe harder but still talk.",
        "Heart and lung fitness, and easy on your joints.")
    val walk1 = Exercise("Walk 10 min", "", walking)
    val walk2 = Exercise("Walk another 10 min", "", walking)
    val walk3 = Exercise("Walk a final 10 min", "", walking)
    val jog = Exercise("Jog 10 min", "", info(
        "Ten minutes of easy running.",
        "Go slowly enough to say short sentences. Walking breaks are fine.",
        "Builds fitness faster than walking, with more impact on your joints."))
    val pedal = Exercise("Pedal machine 10 min", "", info(
        "Ten minutes of pedalling.",
        "Steady pace, with some resistance, so you breathe harder.",
        "Fitness and leg endurance with very little impact."))
    val boxing = Exercise("Shadow boxing 10 min", "", info(
        "Boxing the air.",
        "Stay light on your feet and throw punches without locking your elbows. Rest when you need to.",
        "Fitness, coordination and shoulder endurance."))
}
