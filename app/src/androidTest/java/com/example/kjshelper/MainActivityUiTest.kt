package com.example.kjshelper

import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivityUiTest {

    @get:Rule
    val activityRule = ActivityScenarioRule(MainActivity::class.java)

    @Test
    fun przelaczanieZakladekDolnegoMenu() {
        onView(withId(R.id.etImieNazwisko)).check(matches(isDisplayed()))

        onView(withId(R.id.nav_czasy)).perform(click())
        onView(withId(R.id.etCzasSekundy)).check(matches(isDisplayed()))

        onView(withId(R.id.nav_wyniki)).perform(click())
        onView(withId(R.id.btnUdostepnijRaport)).check(matches(isDisplayed()))

        onView(withId(R.id.nav_historia)).perform(click())
        onView(withId(R.id.btnWyczyscHistorie)).check(matches(isDisplayed()))

        onView(withId(R.id.nav_zawodnicy)).perform(click())
        onView(withId(R.id.btnDodajZawodnika)).check(matches(isDisplayed()))
    }
}