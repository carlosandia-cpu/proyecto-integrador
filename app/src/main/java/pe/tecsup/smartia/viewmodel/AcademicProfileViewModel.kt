package pe.tecsup.smartia.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pe.tecsup.smartia.data.repository.AcademicProfile
import pe.tecsup.smartia.data.repository.AcademicProfileRepository
import pe.tecsup.smartia.data.repository.OfficialGrade
import pe.tecsup.smartia.data.repository.AiPracticeRecord
import pe.tecsup.smartia.data.repository.ContestAttempt

internal sealed interface ProfileSection<out T> {
    data object Loading : ProfileSection<Nothing>
    data class Ready<T>(val data: T) : ProfileSection<T>
    data class Error(val message: String) : ProfileSection<Nothing>
}
internal data class AcademicProfileState(
    val diagnosis: ProfileSection<AcademicProfile> = ProfileSection.Loading,
    val grades: ProfileSection<List<OfficialGrade>> = ProfileSection.Loading,
    val aiHistory: ProfileSection<List<AiPracticeRecord>> = ProfileSection.Loading,
    val contests: ProfileSection<List<ContestAttempt>> = ProfileSection.Loading
)
internal class AcademicProfileViewModel : ViewModel() {
    private val mutableState = MutableStateFlow(AcademicProfileState())
    val state: StateFlow<AcademicProfileState> = mutableState.asStateFlow()
    private var loadJob: Job? = null

    fun load(studentId: Long, repository: AcademicProfileRepository) {
        loadJob?.cancel()
        mutableState.value = AcademicProfileState()
        loadJob = viewModelScope.launch {
            // Cada fuente conserva su propio estado de error; no se mezclan métricas ni calificaciones.
            val diagnosis = fetch { repository.load(studentId) }
            mutableState.value = mutableState.value.copy(diagnosis = diagnosis)
            val grades = fetch { repository.officialGrades() }
            mutableState.value = mutableState.value.copy(grades = grades)
            val history = fetch { repository.aiHistory() }
            mutableState.value = mutableState.value.copy(aiHistory = history)
            val contests = fetch { repository.contests() }
            mutableState.value = mutableState.value.copy(contests = contests)
        }
    }
    private suspend fun <T> fetch(block: () -> T): ProfileSection<T> = try {
        ProfileSection.Ready(withContext(Dispatchers.IO) { block() })
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: Exception) {
        ProfileSection.Error(failure.localizedMessage ?: "No se pudo cargar esta sección.")
    }
    fun reset() {
        loadJob?.cancel()
        loadJob = null
        mutableState.value = AcademicProfileState()
    }
}
