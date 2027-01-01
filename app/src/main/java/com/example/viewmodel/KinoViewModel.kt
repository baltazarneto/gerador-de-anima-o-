package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiAnimationService
import com.example.data.ProjectRepository
import com.example.media.ExportResult
import com.example.media.VideoExporter
import com.example.model.AspectRatioOption
import com.example.model.KinoProject
import com.example.model.KinoScene
import com.example.model.VisualStyle
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ProjectsUiState {
    data object Loading : ProjectsUiState
    data class Success(val projects: List<KinoProject>) : ProjectsUiState
    data class Error(val message: String) : ProjectsUiState
}

sealed interface GenerationUiState {
    data object Idle : GenerationUiState
    data class Generating(val charsReceived: Int, val phaseLabel: String) : GenerationUiState
    data class Error(val message: String) : GenerationUiState
}

sealed interface SceneRefineState {
    data object Idle : SceneRefineState
    data object Refining : SceneRefineState
    data class Error(val message: String) : SceneRefineState
}

sealed interface ExportUiState {
    data object Idle : ExportUiState
    data class Exporting(val progress: Float, val frame: Int, val totalFrames: Int) : ExportUiState
    data class Done(val result: ExportResult) : ExportUiState
    data class Error(val message: String) : ExportUiState
}

class KinoViewModel(
    private val repository: ProjectRepository,
    private val aiService: AiAnimationService,
    private val currentUserId: String
) : ViewModel() {

    val projectsState: StateFlow<ProjectsUiState> = repository.observeProjects(currentUserId)
        .map<List<KinoProject>, ProjectsUiState> { ProjectsUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing projects", rootError)
            emit(ProjectsUiState.Error(rootError.message ?: "Erro ao carregar projetos da nuvem."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = ProjectsUiState.Loading
        )

    private val _generationState = MutableStateFlow<GenerationUiState>(GenerationUiState.Idle)
    val generationState: StateFlow<GenerationUiState> = _generationState.asStateFlow()

    private val _sceneRefineState = MutableStateFlow<SceneRefineState>(SceneRefineState.Idle)
    val sceneRefineState: StateFlow<SceneRefineState> = _sceneRefineState.asStateFlow()

    private val _exportState = MutableStateFlow<ExportUiState>(ExportUiState.Idle)
    val exportState: StateFlow<ExportUiState> = _exportState.asStateFlow()

    private val _activeProject = MutableStateFlow<KinoProject?>(null)
    val activeProject: StateFlow<KinoProject?> = _activeProject.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private var exportJob: Job? = null
    private var generationJob: Job? = null

    fun clearToast() {
        _toastMessage.value = null
    }

    fun clearGenerationError() {
        if (_generationState.value is GenerationUiState.Error) {
            _generationState.value = GenerationUiState.Idle
        }
    }

    fun clearSceneRefineState() {
        _sceneRefineState.value = SceneRefineState.Idle
    }

    fun openProject(project: KinoProject) {
        _activeProject.value = project
    }

    fun closePlayer() {
        _activeProject.value = null
    }

    fun generateAnimation(
        storyPrompt: String,
        aspectRatio: AspectRatioOption,
        visualStyle: VisualStyle,
        sceneCount: Int,
        onReadyToPlay: (KinoProject) -> Unit
    ) {
        val trimmed = storyPrompt.trim()
        if (trimmed.length < 8) {
            _generationState.value = GenerationUiState.Error("Descreva sua história com pelo menos algumas palavras.")
            return
        }
        generationJob?.cancel()
        generationJob = viewModelScope.launch {
            _generationState.value = GenerationUiState.Generating(0, "Iniciando diretor de IA...")
            try {
                val generated = aiService.generateAnimation(
                    storyPrompt = trimmed,
                    aspectRatio = aspectRatio,
                    visualStyle = visualStyle,
                    sceneCount = sceneCount,
                    onStreamProgress = { chars, phase ->
                        _generationState.value = GenerationUiState.Generating(chars, phase)
                    }
                )
                val saveResult = repository.createProject(generated)
                val finalProject = saveResult.getOrElse { err ->
                    Log.w(TAG, "Project generated but cloud save failed", err)
                    _toastMessage.value = "Animação criada (erro ao salvar na nuvem: ${err.localizedMessage ?: "desconhecido"})."
                    generated
                }
                if (saveResult.isSuccess) {
                    _toastMessage.value = "Animação gerada e salva na nuvem!"
                }
                _generationState.value = GenerationUiState.Idle
                _activeProject.value = finalProject
                onReadyToPlay(finalProject)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI animation generation timed out", e)
                _generationState.value = GenerationUiState.Error("Tempo esgotado ao gerar a animação. Tente novamente.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI animation generation failed", e)
                _generationState.value = GenerationUiState.Error(
                    e.localizedMessage ?: "Falha ao gerar animação com IA."
                )
            }
        }
    }

    fun duplicateTemplateToCloud(template: KinoProject, openImmediately: Boolean = true) {
        viewModelScope.launch {
            val copy = template.copy(id = "", userId = currentUserId, isTemplate = false)
            val res = repository.createProject(copy)
            res.onSuccess { saved ->
                _toastMessage.value = "Modelo salvo na sua biblioteca!"
                if (openImmediately) _activeProject.value = saved
            }.onFailure { err ->
                _toastMessage.value = "Erro ao duplicar: ${err.localizedMessage ?: "tente novamente"}"
                if (openImmediately) _activeProject.value = template
            }
        }
    }

    fun updateSceneAndPersist(sceneIndex: Int, updatedScene: KinoScene) {
        val current = _activeProject.value ?: return
        if (sceneIndex !in current.scenes.indices) return
        val newScenes = current.scenes.toMutableList().apply { this[sceneIndex] = updatedScene }
        val updatedProject = current.copy(scenes = newScenes)
        _activeProject.value = updatedProject
        persistIfOwned(updatedProject)
    }

    fun updateProjectMetaAndPersist(title: String? = null, aspectRatio: AspectRatioOption? = null) {
        val current = _activeProject.value ?: return
        val updated = current.copy(
            title = title?.trim()?.ifBlank { current.title }?.take(120) ?: current.title,
            aspectRatio = aspectRatio?.wireValue ?: current.aspectRatio
        )
        _activeProject.value = updated
        persistIfOwned(updated)
    }

    fun refineSceneWithAi(sceneIndex: Int, instruction: String, onDone: (KinoScene) -> Unit) {
        val current = _activeProject.value ?: return
        if (sceneIndex !in current.scenes.indices) return
        val clean = instruction.trim()
        if (clean.length < 4) {
            _sceneRefineState.value = SceneRefineState.Error("Descreva o que deseja melhorar nesta cena.")
            return
        }
        viewModelScope.launch {
            _sceneRefineState.value = SceneRefineState.Refining
            try {
                val refined = aiService.refineScene(current, current.scenes[sceneIndex], clean)
                updateSceneAndPersist(sceneIndex, refined)
                _sceneRefineState.value = SceneRefineState.Idle
                _toastMessage.value = "Cena refinada com IA!"
                onDone(refined)
            } catch (e: TimeoutCancellationException) {
                _sceneRefineState.value = SceneRefineState.Error("Tempo esgotado. Tente novamente.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Scene refine failed", e)
                _sceneRefineState.value = SceneRefineState.Error(
                    e.localizedMessage ?: "Falha ao refinar cena."
                )
            }
        }
    }

    fun deleteProject(projectId: String) {
        if (projectId.isBlank()) return
        viewModelScope.launch {
            val res = repository.deleteProject(projectId)
            res.onSuccess {
                if (_activeProject.value?.id == projectId) _activeProject.value = null
                _toastMessage.value = "Projeto excluído."
            }.onFailure { err ->
                _toastMessage.value = "Erro ao excluir: ${err.localizedMessage ?: "tente novamente"}"
            }
        }
    }

    fun startExport(context: Context, project: KinoProject, fps: Int) {
        exportJob?.cancel()
        exportJob = viewModelScope.launch {
            _exportState.value = ExportUiState.Exporting(0f, 0, 1)
            val result = VideoExporter.exportToMp4(
                context = context.applicationContext,
                project = project,
                exportFps = fps
            ) { progress, frame, total ->
                _exportState.value = ExportUiState.Exporting(progress, frame, total)
            }
            result.onSuccess { exported ->
                _exportState.value = ExportUiState.Done(exported)
            }.onFailure { err ->
                _exportState.value = ExportUiState.Error(
                    err.localizedMessage ?: "Não foi possível exportar o vídeo MP4."
                )
            }
        }
    }

    fun cancelExportOrDismiss() {
        exportJob?.cancel()
        exportJob = null
        _exportState.value = ExportUiState.Idle
    }

    private fun persistIfOwned(project: KinoProject) {
        if (project.isTemplate || project.id.isBlank()) return
        viewModelScope.launch {
            val res = repository.updateProject(project)
            res.onFailure { err ->
                Log.w(TAG, "Failed to sync edit to Firestore", err)
                _toastMessage.value = "Alteração local (falha ao sincronizar: ${err.localizedMessage ?: "erro"})."
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        exportJob?.cancel()
        generationJob?.cancel()
    }

    private companion object {
        const val TAG = "KinoViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
