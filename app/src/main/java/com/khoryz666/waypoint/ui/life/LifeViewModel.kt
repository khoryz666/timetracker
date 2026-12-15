package com.khoryz666.waypoint.ui.life

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.khoryz666.waypoint.AppContainer
import com.khoryz666.waypoint.data.BalanceEvent
import com.khoryz666.waypoint.data.Settings
import com.khoryz666.waypoint.data.SleepRecord
import com.khoryz666.waypoint.data.TrackUnit
import com.khoryz666.waypoint.domain.BalanceKind
import com.khoryz666.waypoint.domain.UnitStatus
import com.khoryz666.waypoint.domain.balanceAt
import com.khoryz666.waypoint.domain.weekStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

data class LifeState(
    val loading: Boolean = true,
    val error: Boolean = false,
    val lastNightMin: Int? = null,
    val weeklyAvgMin: Int? = null,
    val targetMin: Int = 420,
    val targetMaxMin: Int = 510,
    val todaySpendMinor: Long = 0,
    val monthSpendMinor: Long = 0,
    val monthBudgetMinor: Long? = null,
    val month: YearMonth? = null,
    val savingsName: String? = null,
    val savingsGoalMinor: Long? = null,
    val savingsBalanceMinor: Long = 0,
    val currency: String = "MYR",
    val patternNights: Int = 0,
    val hasSleep: Boolean = false,
    val hasSpending: Boolean = false,
)

/** 13 Life: sleep, spending and savings totals from Room, with an honest pattern line. */
class LifeViewModel(private val c: AppContainer) : ViewModel() {
    private val day = c.clock.ticks(60_000).map { c.clock.today() }.distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<LifeState> = day.flatMapLatest { today ->
        combine(
            c.settings.settings,
            c.db.sleep().observeBetween(today.minusDays(400), today.plusDays(2)),
            c.db.balance().observeAll(),
            c.db.units().observeAll(),
        ) { s, sleep, balance, units -> build(today, s, sleep, balance, units) }
    }.catch { emit(LifeState(loading = false, error = true)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LifeState())

    private fun build(today: LocalDate, s: Settings, sleep: List<SleepRecord>, balance: List<BalanceEvent>, units: List<TrackUnit>): LifeState {
        val week = today.weekStart(s.profile.weekStart)
        val weekRecords = sleep.filter { it.date >= week && it.date < week.plusDays(7) }
        val monthly = YearMonth.from(today)
        val spending = balance.filter { it.kind == BalanceKind.DELTA && it.amount < 0 }
        val todaySpend = spending.filter { c.clock.dateOf(it.occurredAt) == today }.sumOf { -it.amount }
        val monthSpend = spending.filter { YearMonth.from(c.clock.dateOf(it.occurredAt)) == monthly }.sumOf { -it.amount }
        val matching = sleep.count { night ->
            night.totalMin < 360 && missedNextStep(night.date.plusDays(1), units)
        }
        return LifeState(
            loading = false,
            error = false,
            lastNightMin = sleep.find { it.date == today }?.totalMin,
            weeklyAvgMin = weekRecords.takeIf { it.isNotEmpty() }?.map { it.totalMin }?.average()?.toInt(),
            targetMin = s.profile.sleep.minTotalMin,
            targetMaxMin = s.profile.sleep.maxTotalMin,
            todaySpendMinor = todaySpend,
            monthSpendMinor = monthSpend,
            monthBudgetMinor = s.profile.monthlySpendingMinor,
            month = monthly,
            savingsName = s.profile.savingsName,
            savingsGoalMinor = s.profile.savings?.amountMinor,
            savingsBalanceMinor = balanceAt(balance).coerceAtLeast(0),
            currency = s.profile.currency,
            patternNights = matching,
            hasSleep = sleep.isNotEmpty(),
            hasSpending = balance.isNotEmpty(),
        )
    }

    /** Saves sleep target, monthly spending cap and savings goal edited from Life. */
    fun updateTargets(sleepMin: Int, sleepMax: Int, monthlyBudgetMinor: Long?, savingsName: String?, savingsAmountMinor: Long?) =
        viewModelScope.launch {
            c.settings.update { s ->
                val sleep = s.profile.sleep.copy(
                    minTotalMin = sleepMin.coerceIn(60, 900),
                    maxTotalMin = sleepMax.coerceIn(sleepMin.coerceIn(60, 900), 1440),
                )
                s.copy(
                    profile = s.profile.copy(
                        sleep = sleep,
                        monthlySpendingMinor = monthlyBudgetMinor,
                        savingsName = savingsName?.trim()?.takeIf { it.isNotEmpty() },
                        savings = savingsAmountMinor?.takeIf { it > 0 }?.let { com.khoryz666.waypoint.domain.SavingsGoal(it, s.profile.savings?.by) },
                    ),
                )
            }
        }

    private fun missedNextStep(day: LocalDate, units: List<TrackUnit>): Boolean {
        if (units.any { it.scheduledFor != null }) {
            return units.any { it.scheduledFor == day && it.status != UnitStatus.DONE }
        }
        // Without planned dates, the step was missed if one was still open and none was done that day.
        val doneThatDay = units.any { it.doneAt?.let { d -> c.clock.dateOf(d) == day } == true }
        val openThatDay = units.any { it.status != UnitStatus.DONE && (it.doneAt == null || c.clock.dateOf(it.doneAt) > day) }
        return day < c.clock.today() && openThatDay && !doneThatDay
    }
}
