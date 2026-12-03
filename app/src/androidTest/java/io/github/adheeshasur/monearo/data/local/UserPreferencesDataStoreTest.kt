package io.github.adheeshasur.monearo.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.adheeshasur.monearo.core.time.MonearoClock
import io.github.adheeshasur.monearo.data.local.datastore.UserPreferencesDataStore
import io.github.adheeshasur.monearo.data.repository.DataStorePreferencesRepository
import io.github.adheeshasur.monearo.domain.model.ThemePreference
import io.github.adheeshasur.monearo.domain.money.CurrencyRegistry
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UserPreferencesDataStoreTest {

    private lateinit var testFile: File
    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var repository: DataStorePreferencesRepository

    private val testClock = object : MonearoClock {
        override fun today(): LocalDate = LocalDate.of(2026, 12, 3)
        override fun currentYearMonth(): YearMonth = YearMonth.of(2026, 12)
        override fun nowEpochMillis(): Long = 1_700_000_000_000L
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Before
    fun setUp() {
        val context: Context = ApplicationProvider.getApplicationContext()
        testFile = File(context.filesDir, "datastore/test_monearo_prefs_${System.nanoTime()}.preferences_pb")
        dataStore = PreferenceDataStoreFactory.create(
            scope = TestScope(UnconfinedTestDispatcher()),
            produceFile = { testFile },
        )
        repository = DataStorePreferencesRepository(
            preferencesDataStore = UserPreferencesDataStore(dataStore, testClock),
            currencyRegistry = CurrencyRegistry(),
        )
    }

    @After
    fun tearDown() {
        testFile.delete()
    }

    @Test
    fun persistsCurrencyThemeOnboardingAndReportingPeriod() = runTest {
        val initial = repository.observePreferences().first()
        assertNull(initial.preferredCurrencyCode)
        assertEquals(ThemePreference.SYSTEM, initial.themePreference)
        assertFalse(initial.onboardingCompleted)
        assertEquals(YearMonth.of(2026, 12), initial.selectedReportingPeriod)

        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking {
                repository.setOnboardingCompleted(true)
            }
        }

        repository.setPreferredCurrencyCode(" lkr ")
        repository.setThemePreference(ThemePreference.DARK)
        repository.setOnboardingCompleted(true)
        repository.setSelectedReportingPeriod(YearMonth.of(2026, 11))

        val updated = repository.observePreferences().first()
        assertEquals("LKR", updated.preferredCurrencyCode)
        assertEquals(ThemePreference.DARK, updated.themePreference)
        assertTrue(updated.onboardingCompleted)
        assertEquals(YearMonth.of(2026, 11), updated.selectedReportingPeriod)

        repository.setThemePreference(ThemePreference.LIGHT)
        assertEquals(ThemePreference.LIGHT, repository.observePreferences().first().themePreference)
        repository.setThemePreference(ThemePreference.SYSTEM)
        assertEquals(ThemePreference.SYSTEM, repository.observePreferences().first().themePreference)

        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking {
                repository.setPreferredCurrencyCode("XXX")
            }
        }
    }

    @Test
    fun completeOnboardingAtomicallySavesCurrencyAndRejectsInvalidCodes() = runTest {
        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking {
                repository.completeOnboarding("DEM")
            }
        }
        val afterInvalid = repository.observePreferences().first()
        assertNull(afterInvalid.preferredCurrencyCode)
        assertFalse(afterInvalid.onboardingCompleted)

        repository.completeOnboarding(" jpy ")
        val completed = repository.observePreferences().first()
        assertEquals("JPY", completed.preferredCurrencyCode)
        assertTrue(completed.onboardingCompleted)
    }
}
