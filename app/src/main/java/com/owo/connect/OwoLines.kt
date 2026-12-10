package com.owo.connect

// What CONNECT's OWO says. Short, friendly, nudges sharing and coming back; never reads anyone's message out loud.
// Facts are well-established ones only: OWO must never teach anyone something false.

import kotlin.random.Random

object OwoLines {
    private fun pick(vararg s: String) = s[Random.nextInt(s.size)]

    fun msg(app: String) = pick("incoming! $app 📨", "caught one from $app!", "$app is calling… well, texting", "new on $app ✨")
    fun sent() = pick("sent! 🚀", "delivered by OWO express 📨", "smooth. they'll never know you didn't open the app 😎", "message away!")
    fun calm() = pick("all caught up. touch grass? 🌱", "inbox zero. legend.", "nothing new. enjoy the quiet ✨")
    fun busy(n: Int) = pick("$n unread… I'm sweating here 💦", "$n messages! people love you", "$n waiting. I'll hold the line")
    fun morning() = pick("good morning ☀ let's see who wrote", "morning! coffee, then chats ☕")
    fun late() = pick("late night chats? 🌙", "still up? reply, then sleep 🌙")
    fun firstChats() = pick("5 apps, 1 inbox. your thumb says thank you 👍", "reply from here, nobody sees you lurking on their story 👀")

    fun tap() = pick("hi!", "OWO on the line ☎", "who should we text?", "o w o", "connecting… ✨")
    fun wake() = pick("I was NOT asleep 👀", "huh? any messages?", "five more minutes…")
    fun drop() = pick("wheee!", "whoa, my headset!", "careful, I'm on a call!", "again! again!")
    fun share() = pick("tell a friend about me? I'm great at parties 🎉", "know someone with 6 chat apps? send them OWO")

    fun promo(name: String, what: String) = "psst… my cousin $name $what. free on the OWO page ✨"

    fun fact() = "did you know? " + FACTS[Random.nextInt(FACTS.size)]
    private val FACTS = listOf(
        "the first text message, \"Merry Christmas\", was sent in 1992.",
        "Ray Tomlinson sent the first email between two computers in 1971.",
        "Ray Tomlinson picked the @ sign for email addresses.",
        "Alexander Graham Bell got his telephone patent in 1876.",
        "Martin Cooper made the first handheld mobile phone call in 1973.",
        "WhatsApp was founded in 2009.",
        "Instagram launched in October 2010.",
        "Telegram launched in 2013.",
        "Jack Dorsey posted the first tweet in March 2006.",
        "\"emoji\" comes from Japanese: e (picture) + moji (character).",
        "Shigetaka Kurita designed one of the first emoji sets in 1999.",
        "Facebook added its Like button in 2009.",
    )
}
