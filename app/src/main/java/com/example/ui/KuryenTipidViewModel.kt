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
import com.example.data.HouseholdMember
import com.example.data.MeterComparisonResult
import com.example.data.MeterReadingState
import com.example.data.PersistedAppState
import com.example.data.PreferencesRepository
import com.example.data.ThemeMode
import com.example.data.UtilityPreset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

enum class AppDestination(val route: String) {
    HOME("home"),
    RATES_AND_SPLIT("rates_and_split"),
    METER_CHECK("meter_check")
}

data class KuryenTipidUiState(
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
    val billSummary: BillSummary = BillCalculator.calculateSummary(
        AppliancePresets.starterHousehold(),
        AppliancePresets.defaultUtility.estimatedRatePerKwh
    ),
    val splitSummary: BillSplitSummary = BillCalculator.calculateSplit(
        summary = BillCalculator.calculateSummary(
            AppliancePresets.starterHousehold(),
            AppliancePresets.defaultUtility.estimatedRatePerKwh
        ),
        mode = BillSplitMode.EVEN,
        evenMemberCount = 2,
        members = PersistedAppState.defaultMembers()
    ),
    val meterComparison: MeterComparisonResult? = null,
    val meterOrderError: Boolean = false
)

class KuryenTipidViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = PreferencesRepository(application)

    private val _uiState = MutableStateFlow(KuryenTipidUiState())
    val uiState: StateFlow<KuryenTipidUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val saved = repository.appStateFlow.first()
            _uiState.value = buildUiState(
                persisted = saved,
                rateInputText = String.format(Locale.US, "%.2f", saved.ratePerKwh),
                rateError = false
            )
        }
    }

    fun adjustApplianceHours(applianceId: String, deltaHours: Double) {
        updateAndPersist { current ->
            val updated = current.appliances.map { item ->
                if (item.id == applianceId) {
                    val raw = (item.hoursPerDay + deltaHours).coerceIn(0.0, 24.0)
                    val snapped = (raw * 2.0).roundToInt() / 2.0
                    item.copy(hoursPerDay = snapped)
                } else {
                    item
                }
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

    fun deleteAppliance(applianceId: String) {
        updateAndPersist { current ->
            current.copy(appliances = current.appliances.filterNot { it.id == applianceId })
        }
    }

    fun restoreStarterHousehold() {
        updateAndPersist { current ->
            current.copy(appliances = AppliancePresets.starterHousehold())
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

    fun renameMember(memberId: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        updateAndPersist { current ->
            val updated = current.members.map { member ->
                if (member.id == memberId) member.copy(name = trimmed) else member
            }
            current.copy(members = updated)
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

    fun updateMeterPrevious(input: String) {
        val cleaned = input.filter { it.isDigit() || it == '.' }
        updateAndPersist { current ->
            current.copy(meterReading = current.meterReading.copy(previousKwhText = cleaned))
        }
    }

    fun updateMeterCurrent(input: String) {
        val cleaned = input.filter { it.isDigit() || it == '.' }
        updateAndPersist { current ->
            current.copy(meterReading = current.meterReading.copy(currentKwhText = cleaned))
        }
    }

    fun adjustMeterBillingDays(delta: Int) {
        updateAndPersist { current ->
            val nextDays = (current.meterReading.billingDays + delta).coerceIn(1, 60)
            current.copy(meterReading = current.meterReading.copy(billingDays = nextDays))
        }
    }

    fun cycleThemeMode() {
        updateAndPersist { current ->
            current.copy(themeMode = current.themeMode.next())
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
            themeMode = currentUi.themeMode
        )

        val nextPersisted = transform(currentPersisted)
        val nextRateText = overrideRateText ?: currentUi.rateInputText
        val nextRateError = overrideRateError ?: currentUi.rateError

        _uiState.value = buildUiState(
            persisted = nextPersisted,
            rateInputText = nextRateText,
            rateError = nextRateError
        )

        viewModelScope.launch {
            repository.saveState(nextPersisted)
        }
    }

    private fun buildUiState(
        persisted: PersistedAppState,
        rateInputText: String,
        rateError: Boolean
    ): KuryenTipidUiState {
        val summary = BillCalculator.calculateSummary(
            appliances = persisted.appliances,
            ratePerKwh = persisted.ratePerKwh
        )
        val splitSummary = BillCalculator.calculateSplit(
            summary = summary,
            mode = persisted.splitMode,
            evenMemberCount = persisted.evenSplitCount,
            members = persisted.members
        )

        val prev = persisted.meterReading.previousKwhText.toDoubleOrNull()
        val curr = persisted.meterReading.currentKwhText.toDoubleOrNull()
        val orderError = prev != null && curr != null && curr < prev
        val meterComparison = if (prev != null && curr != null && !orderError) {
            BillCalculator.calculateMeterComparison(
                previousKwh = prev,
                currentKwh = curr,
                billingDays = persisted.meterReading.billingDays,
                ratePerKwh = persisted.ratePerKwh,
                estimatedMonthlyKwh = summary.totalMonthlyKwh
            )
        } else {
            null
        }

        return KuryenTipidUiState(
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
            billSummary = summary,
            splitSummary = splitSummary,
            meterComparison = meterComparison,
            meterOrderError = orderError
        )
    }
}
