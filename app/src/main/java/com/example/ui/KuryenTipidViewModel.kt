package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ApplianceItem
import com.example.data.AppliancePresets
import com.example.data.BillCalculator
import com.example.data.BillSplitMode
import com.example.data.BillSplitSummary
import com.example.data.BillSummary
import com.example.data.DiscountType
import com.example.data.HouseholdMember
import com.example.data.MeterCheckMode
import com.example.data.MeterComparisonResult
import com.example.data.MeterHistoryEntry
import com.example.data.MeterReadingState
import com.example.data.MonthlyKwhComparisonResult
import com.example.data.PersistedAppState
import com.example.data.PreferencesRepository
import com.example.data.ThemeMode
import com.example.data.UsagePattern
import com.example.data.UtilityPreset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

enum class AppDestination(val route: String) {
    HOME("home"),
    RATES_AND_SPLIT("rates_and_split"),
    METER_CHECK("meter_check")
}

data class DeletedApplianceUndo(
    val item: ApplianceItem,
    val index: Int
)

data class KuryenTipidUiState(
    val isHydrated: Boolean = false,
    val appliances: List<ApplianceItem> = AppliancePresets.starterHousehold(),
    val utilityPresetId: String = AppliancePresets.defaultUtility.id,
    val utilityName: String = AppliancePresets.defaultUtility.name,
    val ratePerKwh: Double = AppliancePresets.defaultUtility.estimatedRatePerKwh,
    val rateInputText: String = String.format(Locale.US, "%.2f", AppliancePresets.defaultUtility.estimatedRatePerKwh),
    val rateError: Boolean = false,
    val splitMode: BillSplitMode = BillSplitMode.EVEN,
    val evenSplitCount: Int = 2,
    val members: List<HouseholdMember> = PersistedAppState.defaultMembers(),
    val meterReading: MeterReadingState = MeterReadingState(),
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val standbyLoadEnabled: Boolean = false,
    val customStandbyKwh: Double = BillCalculator.STANDBY_PHANTOM_KWH_PER_MONTH,
    val discountType: DiscountType = DiscountType.NONE,
    val hasCompletedOnboarding: Boolean = true,
    val seenPowerBehaviorCoach: Boolean = false,
    val seenTrueRateCoach: Boolean = false,
    val meterHistory: List<MeterHistoryEntry> = emptyList(),
    val customGeminiApiKey: String = "",
    val billSummary: BillSummary = BillCalculator.calculateSummary(
        appliances = AppliancePresets.starterHousehold(),
        ratePerKwh = AppliancePresets.defaultUtility.estimatedRatePerKwh,
        utilityPresetId = AppliancePresets.defaultUtility.id
    ),
    val splitSummary: BillSplitSummary = BillCalculator.calculateSplit(
        summary = BillCalculator.calculateSummary(
            appliances = AppliancePresets.starterHousehold(),
            ratePerKwh = AppliancePresets.defaultUtility.estimatedRatePerKwh,
            utilityPresetId = AppliancePresets.defaultUtility.id
        ),
        mode = BillSplitMode.EVEN,
        evenMemberCount = 2,
        members = PersistedAppState.defaultMembers()
    ),
    val meterComparison: MeterComparisonResult? = null,
    val meterRolloverPrompt: Boolean = false,
    val monthlyComparison: MonthlyKwhComparisonResult? = null
)

class KuryenTipidViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = PreferencesRepository(application)

    private val _uiState = MutableStateFlow(KuryenTipidUiState())
    val uiState: StateFlow<KuryenTipidUiState> = _uiState.asStateFlow()

    private var lastDeleted: DeletedApplianceUndo? = null

    init {
        viewModelScope.launch {
            val saved = repository.appStateFlow.first()
            val savedKey = repository.customGeminiApiKeyFlow.first()
            _uiState.value = buildUiState(
                persisted = saved,
                rateInputText = String.format(Locale.US, "%.2f", saved.ratePerKwh),
                rateError = false,
                isHydrated = true,
                customGeminiApiKey = savedKey
            )
        }
    }

    fun adjustApplianceHours(applianceId: String, deltaHours: Double) {
        updateAndPersist { current ->
            val updated = current.appliances.map { item ->
                if (item.id == applianceId) {
                    val baseHours = item.resolvedUsagePattern().effectiveDailyAverage()
                    val raw = (baseHours + deltaHours).coerceIn(0.0, 24.0)
                    val snapped = (raw * 2.0).roundToInt() / 2.0
                    applyDailyHoursToItem(item, snapped)
                } else {
                    item
                }
            }
            current.copy(appliances = updated)
        }
    }

    fun setApplianceHoursExact(applianceId: String, hours: Double) {
        val clamped = ((hours.coerceIn(0.0, 24.0)) * 100.0).roundToInt() / 100.0
        updateAndPersist { current ->
            val updated = current.appliances.map { item ->
                if (item.id == applianceId) {
                    applyDailyHoursToItem(item, clamped)
                } else {
                    item
                }
            }
            current.copy(appliances = updated)
        }
    }

    fun applyTipidSimulation(updatedHoursById: Map<String, Double>) {
        if (updatedHoursById.isEmpty()) return
        updateAndPersist { current ->
            val updated = current.appliances.map { item ->
                val newHours = updatedHoursById[item.id]
                if (newHours != null) {
                    val clamped = ((newHours.coerceIn(0.0, 24.0)) * 10.0).roundToInt() / 10.0
                    applyDailyHoursToItem(item, clamped)
                } else {
                    item
                }
            }
            current.copy(appliances = updated)
        }
    }

    private fun applyDailyHoursToItem(item: ApplianceItem, newHours: Double): ApplianceItem {
        val currentPattern = item.resolvedUsagePattern()
        val nextPattern = when (currentPattern) {
            is UsagePattern.DailyAverage -> currentPattern.copy(hoursPerDay = newHours)
            is UsagePattern.WeekdayWeekend, is UsagePattern.Custom7Day ->
                UsagePattern.DailyAverage(hoursPerDay = newHours, daysPerWeek = 7)
        }
        return item.copy(
            hoursPerDay = newHours,
            daysPerWeek = (nextPattern as UsagePattern.DailyAverage).daysPerWeek,
            usagePattern = nextPattern
        )
    }

    fun toggleApplianceEnabled(applianceId: String) {
        updateAndPersist { current ->
            val updated = current.appliances.map { item ->
                if (item.id == applianceId) item.copy(isEnabled = !item.isEnabled) else item
            }
            current.copy(appliances = updated)
        }
    }

    fun upsertAppliance(item: ApplianceItem) {
        updateAndPersist { current ->
            val exists = current.appliances.any { it.id == item.id }
            val updated = if (exists) {
                current.appliances.map { if (it.id == item.id) item else it }
            } else {
                listOf(item) + current.appliances
            }
            current.copy(appliances = updated)
        }
    }

    fun deleteAppliance(applianceId: String): ApplianceItem? {
        val currentList = _uiState.value.appliances
        val index = currentList.indexOfFirst { it.id == applianceId }
        if (index < 0) return null
        val removed = currentList[index]
        lastDeleted = DeletedApplianceUndo(item = removed, index = index)
        updateAndPersist { current ->
            current.copy(appliances = current.appliances.filterNot { it.id == applianceId })
        }
        return removed
    }

    fun undoLastDelete() {
        val undo = lastDeleted ?: return
        lastDeleted = null
        updateAndPersist { current ->
            if (current.appliances.any { it.id == undo.item.id }) return@updateAndPersist current
            val mutable = current.appliances.toMutableList()
            val insertAt = undo.index.coerceIn(0, mutable.size)
            mutable.add(insertAt, undo.item)
            current.copy(appliances = mutable)
        }
    }

    fun restoreStarterHousehold() {
        updateAndPersist { current ->
            current.copy(appliances = AppliancePresets.starterHousehold())
        }
    }

    fun completeOnboarding(
        selectedPreset: UtilityPreset?,
        customRate: Double?,
        selectedAppliances: List<ApplianceItem>?
    ) {
        val rate = when {
            customRate != null && customRate > 0.0 -> customRate.coerceIn(0.5, 500.0)
            selectedPreset != null -> selectedPreset.estimatedRatePerKwh
            else -> _uiState.value.ratePerKwh
        }
        val formattedRate = String.format(Locale.US, "%.2f", rate)
        updateAndPersist(
            overrideRateText = formattedRate,
            overrideRateError = false
        ) { current ->
            val nextPresetId = when {
                customRate != null && customRate > 0.0 && selectedPreset?.id == "custom" -> "custom"
                selectedPreset != null -> selectedPreset.id
                else -> current.utilityPresetId
            }
            val nextUtilityName = when {
                customRate != null && customRate > 0.0 && selectedPreset?.id == "custom" -> "Custom"
                selectedPreset != null -> selectedPreset.name
                else -> current.utilityName
            }
            val nextAppliances = if (!selectedAppliances.isNullOrEmpty()) {
                selectedAppliances
            } else {
                current.appliances
            }
            current.copy(
                utilityPresetId = nextPresetId,
                utilityName = nextUtilityName,
                ratePerKwh = rate,
                appliances = nextAppliances,
                hasCompletedOnboarding = true
            )
        }
    }

    fun skipOnboarding() {
        updateAndPersist { current ->
            current.copy(hasCompletedOnboarding = true)
        }
    }

    fun replayOnboarding() {
        updateAndPersist { current ->
            current.copy(hasCompletedOnboarding = false)
        }
    }

    fun dismissPowerBehaviorCoach() {
        updateAndPersist { current ->
            current.copy(seenPowerBehaviorCoach = true)
        }
    }

    fun dismissTrueRateCoach() {
        updateAndPersist { current ->
            current.copy(seenTrueRateCoach = true)
        }
    }

    fun selectUtilityPreset(preset: UtilityPreset) {
        val formattedRate = String.format(Locale.US, "%.2f", preset.estimatedRatePerKwh)
        updateAndPersist(
            overrideRateText = formattedRate,
            overrideRateError = false
        ) { current ->
            current.copy(
                utilityPresetId = preset.id,
                utilityName = preset.name,
                ratePerKwh = preset.estimatedRatePerKwh
            )
        }
    }

    fun updateRateInput(rawInput: String) {
        val cleaned = rawInput.filter { it.isDigit() || it == '.' }
        val parsed = cleaned.toDoubleOrNull()
        val isValid = parsed != null && parsed > 0.0 && parsed <= 500.0

        if (!isValid) {
            _uiState.update { it.copy(rateInputText = cleaned, rateError = true) }
            return
        }

        val matchingPreset = AppliancePresets.utilityPresets.firstOrNull {
            it.id != "custom" && kotlin.math.abs(it.estimatedRatePerKwh - parsed) < 0.001 &&
                it.id == _uiState.value.utilityPresetId
        }
        val nextPresetId = matchingPreset?.id ?: "custom"
        val nextUtilityName = matchingPreset?.name ?: if (_uiState.value.utilityPresetId == "custom") {
            "Custom"
        } else {
            "${_uiState.value.utilityName} (Edited)"
        }

        updateAndPersist(
            overrideRateText = cleaned,
            overrideRateError = false
        ) { current ->
            current.copy(
                utilityPresetId = nextPresetId,
                utilityName = nextUtilityName.replace(" (Edited) (Edited)", " (Edited)"),
                ratePerKwh = parsed
            )
        }
    }

    fun applyTrueRate(lastBillPesos: Double, lastTotalKwh: Double): Boolean {
        if (lastBillPesos <= 0.0 || lastTotalKwh <= 0.0) return false
        val computed = (lastBillPesos / lastTotalKwh).coerceIn(0.5, 500.0)
        val formatted = String.format(Locale.US, "%.2f", computed)
        updateAndPersist(
            overrideRateText = formatted,
            overrideRateError = false
        ) { current ->
            current.copy(
                utilityPresetId = "custom",
                utilityName = "True Rate",
                ratePerKwh = computed,
                seenTrueRateCoach = true
            )
        }
        return true
    }

    fun toggleStandbyLoad(enabled: Boolean) {
        updateAndPersist { current ->
            current.copy(standbyLoadEnabled = enabled)
        }
    }

    fun calibrateStandbyFromVariance(recommendedKwh: Double) {
        val clamped = recommendedKwh.coerceIn(5.0, 120.0)
        val rounded = (clamped * 2.0).roundToInt() / 2.0
        updateAndPersist { current ->
            current.copy(
                standbyLoadEnabled = true,
                customStandbyKwh = rounded
            )
        }
    }

    fun setDiscountType(discountType: DiscountType) {
        updateAndPersist { current ->
            current.copy(discountType = discountType)
        }
    }

    fun setSplitMode(mode: BillSplitMode) {
        updateAndPersist { current ->
            current.copy(splitMode = mode)
        }
    }

    fun adjustEvenSplitCount(delta: Int) {
        updateAndPersist { current ->
            val next = (current.evenSplitCount + delta).coerceIn(1, 20)
            current.copy(evenSplitCount = next)
        }
    }

    fun addMember(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        updateAndPersist { current ->
            val nextMember = HouseholdMember(
                id = "member_${UUID.randomUUID().toString().take(8)}",
                name = trimmed
            )
            current.copy(members = current.members + nextMember)
        }
    }

    fun removeMember(memberId: String) {
        updateAndPersist { current ->
            if (current.members.size <= 1) return@updateAndPersist current
            val updatedMembers = current.members.filterNot { it.id == memberId }
            val updatedAppliances = current.appliances.map { item ->
                if (item.assignedMemberId == memberId) item.copy(assignedMemberId = null) else item
            }
            current.copy(
                members = updatedMembers,
                appliances = updatedAppliances
            )
        }
    }

    fun assignApplianceToMember(applianceId: String, memberId: String?) {
        updateAndPersist { current ->
            val updated = current.appliances.map { item ->
                if (item.id == applianceId) item.copy(assignedMemberId = memberId) else item
            }
            current.copy(appliances = updated)
        }
    }

    fun setMeterCheckMode(mode: MeterCheckMode) {
        updateAndPersist { current ->
            current.copy(meterReading = current.meterReading.copy(mode = mode))
        }
    }

    fun switchToMonthlyComparisonPrefilled() {
        updateAndPersist { current ->
            val prev = current.meterReading.previousKwhText
            val curr = current.meterReading.currentKwhText
            current.copy(
                meterReading = current.meterReading.copy(
                    mode = MeterCheckMode.MONTHLY_COMPARISON,
                    lastMonthKwhText = prev.ifBlank { current.meterReading.lastMonthKwhText },
                    thisMonthKwhText = curr.ifBlank { current.meterReading.thisMonthKwhText },
                    rolloverConfirmed = false
                )
            )
        }
    }

    fun updateMeterPrevious(input: String) {
        val cleaned = input.filter { it.isDigit() || it == '.' }
        updateAndPersist { current ->
            current.copy(
                meterReading = current.meterReading.copy(
                    previousKwhText = cleaned,
                    rolloverConfirmed = false
                )
            )
        }
    }

    fun updateMeterCurrent(input: String) {
        val cleaned = input.filter { it.isDigit() || it == '.' }
        updateAndPersist { current ->
            current.copy(
                meterReading = current.meterReading.copy(
                    currentKwhText = cleaned,
                    rolloverConfirmed = false
                )
            )
        }
    }

    fun confirmMeterRollover(confirmed: Boolean, dialDigits: Int? = null) {
        updateAndPersist { current ->
            current.copy(
                meterReading = current.meterReading.copy(
                    rolloverConfirmed = confirmed,
                    rolloverDialDigits = dialDigits ?: current.meterReading.rolloverDialDigits
                )
            )
        }
    }

    fun updateLastMonthKwh(input: String) {
        val cleaned = input.filter { it.isDigit() || it == '.' }
        updateAndPersist { current ->
            current.copy(meterReading = current.meterReading.copy(lastMonthKwhText = cleaned))
        }
    }

    fun updateThisMonthKwh(input: String) {
        val cleaned = input.filter { it.isDigit() || it == '.' }
        updateAndPersist { current ->
            current.copy(meterReading = current.meterReading.copy(thisMonthKwhText = cleaned))
        }
    }

    fun adjustMeterBillingDays(delta: Int) {
        updateAndPersist { current ->
            val nextDays = (current.meterReading.billingDays + delta).coerceIn(1, 60)
            current.copy(meterReading = current.meterReading.copy(billingDays = nextDays))
        }
    }

    fun saveCurrentMeterCheckToHistory(customLabel: String? = null) {
        val state = _uiState.value
        val now = System.currentTimeMillis()
        val defaultLabel = SimpleDateFormat("MMM d", Locale.US).format(Date(now))
        val entryLabel = customLabel?.trim()?.takeIf { it.isNotEmpty() } ?: defaultLabel

        val entry = when (state.meterReading.mode) {
            MeterCheckMode.CUMULATIVE_DIAL -> {
                val meter = state.meterComparison ?: return
                MeterHistoryEntry(
                    id = "mh_${UUID.randomUUID().toString().take(8)}",
                    recordedAtEpochMs = now,
                    label = entryLabel,
                    actualKwh = meter.actualKwh,
                    actualBill = meter.actualBill,
                    estimatedKwh = meter.projectedPeriodKwh,
                    varianceKwh = meter.varianceKwh
                )
            }
            MeterCheckMode.MONTHLY_COMPARISON -> {
                val monthly = state.monthlyComparison ?: return
                MeterHistoryEntry(
                    id = "mh_${UUID.randomUUID().toString().take(8)}",
                    recordedAtEpochMs = now,
                    label = entryLabel,
                    actualKwh = monthly.thisMonthKwh,
                    actualBill = monthly.thisMonthBill,
                    estimatedKwh = monthly.projectedMonthlyKwh,
                    varianceKwh = monthly.varianceVsListKwh
                )
            }
        }

        updateAndPersist { current ->
            val updatedHistory = (current.meterHistory + entry).takeLast(12)
            current.copy(meterHistory = updatedHistory)
        }
    }

    fun deleteMeterHistoryEntry(entryId: String) {
        updateAndPersist { current ->
            current.copy(meterHistory = current.meterHistory.filterNot { it.id == entryId })
        }
    }

    fun cycleThemeMode() {
        updateAndPersist { current ->
            current.copy(themeMode = current.themeMode.next())
        }
    }

    fun saveCustomGeminiApiKey(rawKey: String) {
        val cleaned = rawKey.trim()
        _uiState.update { it.copy(customGeminiApiKey = cleaned) }
        viewModelScope.launch {
            repository.saveCustomGeminiApiKey(cleaned)
        }
    }

    private fun updateAndPersist(
        overrideRateText: String? = null,
        overrideRateError: Boolean? = null,
        transform: (PersistedAppState) -> PersistedAppState
    ) {
        val currentUi = _uiState.value
        val currentPersisted = PersistedAppState(
            appliances = currentUi.appliances,
            utilityPresetId = currentUi.utilityPresetId,
            utilityName = currentUi.utilityName,
            ratePerKwh = currentUi.ratePerKwh,
            splitMode = currentUi.splitMode,
            evenSplitCount = currentUi.evenSplitCount,
            members = currentUi.members,
            meterReading = currentUi.meterReading,
            themeMode = currentUi.themeMode,
            standbyLoadEnabled = currentUi.standbyLoadEnabled,
            customStandbyKwh = currentUi.customStandbyKwh,
            discountType = currentUi.discountType,
            hasCompletedOnboarding = currentUi.hasCompletedOnboarding,
            seenPowerBehaviorCoach = currentUi.seenPowerBehaviorCoach,
            seenTrueRateCoach = currentUi.seenTrueRateCoach,
            meterHistory = currentUi.meterHistory
        )

        val nextPersisted = transform(currentPersisted)
        val nextRateText = overrideRateText ?: currentUi.rateInputText
        val nextRateError = overrideRateError ?: currentUi.rateError

        _uiState.value = buildUiState(
            persisted = nextPersisted,
            rateInputText = nextRateText,
            rateError = nextRateError,
            isHydrated = true,
            customGeminiApiKey = currentUi.customGeminiApiKey
        )

        viewModelScope.launch {
            repository.saveState(nextPersisted)
        }
    }

    private fun buildUiState(
        persisted: PersistedAppState,
        rateInputText: String,
        rateError: Boolean,
        isHydrated: Boolean,
        customGeminiApiKey: String
    ): KuryenTipidUiState {
        val summary = BillCalculator.calculateSummary(
            appliances = persisted.appliances,
            ratePerKwh = persisted.ratePerKwh,
            utilityPresetId = persisted.utilityPresetId,
            standbyLoadEnabled = persisted.standbyLoadEnabled,
            discountType = persisted.discountType,
            standbyKwhOverride = persisted.customStandbyKwh
        )
        val splitSummary = BillCalculator.calculateSplit(
            summary = summary,
            mode = persisted.splitMode,
            evenMemberCount = persisted.evenSplitCount,
            members = persisted.members
        )

        val prev = persisted.meterReading.previousKwhText.toDoubleOrNull()
        val curr = persisted.meterReading.currentKwhText.toDoubleOrNull()
        val isLowerDial = prev != null && curr != null && curr < prev
        val rolloverPrompt = isLowerDial && !persisted.meterReading.rolloverConfirmed

        val meterComparison = if (prev != null && curr != null && (!isLowerDial || persisted.meterReading.rolloverConfirmed)) {
            BillCalculator.calculateMeterComparison(
                previousKwh = prev,
                currentKwh = curr,
                billingDays = persisted.meterReading.billingDays,
                ratePerKwh = summary.effectiveRatePerKwh,
                estimatedMonthlyKwh = summary.totalMonthlyKwh,
                allowRollover = persisted.meterReading.rolloverConfirmed,
                rolloverDialDigits = persisted.meterReading.rolloverDialDigits
            )
        } else {
            null
        }

        val lastMonth = persisted.meterReading.lastMonthKwhText.toDoubleOrNull()
        val thisMonth = persisted.meterReading.thisMonthKwhText.toDoubleOrNull()
        val monthlyComparison = if (lastMonth != null && thisMonth != null) {
            BillCalculator.calculateMonthlyComparison(
                lastMonthKwh = lastMonth,
                thisMonthKwh = thisMonth,
                ratePerKwh = summary.effectiveRatePerKwh,
                estimatedMonthlyKwh = summary.totalMonthlyKwh
            )
        } else {
            null
        }

        return KuryenTipidUiState(
            isHydrated = isHydrated,
            appliances = persisted.appliances,
            utilityPresetId = persisted.utilityPresetId,
            utilityName = persisted.utilityName,
            ratePerKwh = persisted.ratePerKwh,
            rateInputText = rateInputText,
            rateError = rateError,
            splitMode = persisted.splitMode,
            evenSplitCount = persisted.evenSplitCount,
            members = persisted.members,
            meterReading = persisted.meterReading,
            themeMode = persisted.themeMode,
            standbyLoadEnabled = persisted.standbyLoadEnabled,
            customStandbyKwh = persisted.customStandbyKwh,
            discountType = persisted.discountType,
            hasCompletedOnboarding = persisted.hasCompletedOnboarding,
            seenPowerBehaviorCoach = persisted.seenPowerBehaviorCoach,
            seenTrueRateCoach = persisted.seenTrueRateCoach,
            meterHistory = persisted.meterHistory,
            customGeminiApiKey = customGeminiApiKey,
            billSummary = summary,
            splitSummary = splitSummary,
            meterComparison = meterComparison,
            meterRolloverPrompt = rolloverPrompt,
            monthlyComparison = monthlyComparison
        )
    }
}
