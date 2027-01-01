package com.example.data

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.model.AspectRatioOption
import com.example.model.KinoProject
import com.example.model.KinoScene
import com.example.model.VisualStyle
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ProjectRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Você precisa entrar com Google para salvar projetos.")

    fun observeProjects(userId: String): Flow<List<KinoProject>> = flow {
        val path = "users/$userId/projects"
        emitAll(
            db.collection("users").document(userId).collection("projects")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc -> mapSnapshotToProject(doc) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createProject(project: KinoProject): Result<KinoProject> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects"
        return try {
            val uid = requireUserId()
            require(project.scenes.isNotEmpty()) { "O projeto precisa ter ao menos 1 cena." }
            val safeTitle = project.title.trim().ifBlank { "Animação sem título" }.take(120)
            val safePrompt = project.storyPrompt.trim().ifBlank { safeTitle }.take(2000)
            val validRatio = AspectRatioOption.fromWire(project.aspectRatio).wireValue
            val validStyle = VisualStyle.fromWire(project.visualStyle).name
            val validFps = project.fps.coerceIn(24L, 60L)
            val limitedScenes = project.scenes.take(12)

            val docRef = db.collection("users").document(uid).collection("projects").document()
            docPath = docRef.path

            val payload = mapOf<String, Any>(
                "userId" to uid,
                "title" to safeTitle,
                "storyPrompt" to safePrompt,
                "aspectRatio" to validRatio,
                "visualStyle" to validStyle,
                "fps" to validFps,
                "scenes" to limitedScenes.map { it.toMap() },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(
                project.copy(
                    id = docRef.id,
                    userId = uid,
                    title = safeTitle,
                    storyPrompt = safePrompt,
                    aspectRatio = validRatio,
                    visualStyle = validStyle,
                    fps = validFps,
                    scenes = limitedScenes,
                    isTemplate = false
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProject(project: KinoProject): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/${project.id}"
        return try {
            val uid = requireUserId()
            require(project.id.isNotBlank()) { "ID do projeto inválido para atualização." }
            require(project.scenes.isNotEmpty()) { "O projeto precisa ter ao menos 1 cena." }
            val safeTitle = project.title.trim().ifBlank { "Animação sem título" }.take(120)
            val safePrompt = project.storyPrompt.trim().ifBlank { safeTitle }.take(2000)
            val validRatio = AspectRatioOption.fromWire(project.aspectRatio).wireValue
            val validStyle = VisualStyle.fromWire(project.visualStyle).name
            val validFps = project.fps.coerceIn(24L, 60L)
            val limitedScenes = project.scenes.take(12)

            val docRef = db.collection("users").document(uid)
                .collection("projects").document(project.id)
            docPath = docRef.path

            val payload = mapOf<String, Any>(
                "title" to safeTitle,
                "storyPrompt" to safePrompt,
                "aspectRatio" to validRatio,
                "visualStyle" to validStyle,
                "fps" to validFps,
                "scenes" to limitedScenes.map { it.toMap() },
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProject(projectId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/$projectId"
        return try {
            val uid = requireUserId()
            require(projectId.isNotBlank()) { "ID do projeto inválido para exclusão." }
            val docRef = db.collection("users").document(uid)
                .collection("projects").document(projectId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun mapSnapshotToProject(doc: DocumentSnapshot): KinoProject? {
        val data = doc.data ?: return null
        val rawScenes = data["scenes"] as? List<*> ?: emptyList<Any>()
        val scenes = rawScenes.mapNotNull { entry ->
            (entry as? Map<String, Any?>)?.let { KinoScene.fromMap(it) }
        }
        return KinoProject(
            id = doc.id,
            userId = data["userId"] as? String ?: "",
            title = data["title"] as? String ?: "Sem título",
            storyPrompt = data["storyPrompt"] as? String ?: "",
            aspectRatio = AspectRatioOption.fromWire(data["aspectRatio"] as? String).wireValue,
            visualStyle = VisualStyle.fromWire(data["visualStyle"] as? String).name,
            fps = (data["fps"] as? Number)?.toLong() ?: 60L,
            scenes = scenes,
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            isTemplate = false
        )
    }
}
