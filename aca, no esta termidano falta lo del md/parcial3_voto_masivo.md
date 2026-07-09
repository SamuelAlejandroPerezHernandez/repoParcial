# Parcial 3 - Voto Masivo (RankeUCA)

Codigo del parcial completo, encima de la base del archivo `sync_api_room_TALLER03.md`.

**Orden de aplicacion (importante):**
1. Aplicas TODO el archivo anterior (`sync_api_room_TALLER03.md`).
2. Aplicas TODO esto.
3. Sync Gradle, build, corres.

## Fuentes usadas
- **PDM3.pdf** -> contrato exacto de `POST /parcialtres/votes`, criterios, wireframes, offline-first, write-through
- **Consumir_una_API_con_Ktor___PDM.html** -> patron POST con Ktor + setBody + contentType
- **Manejar_errores_y_recarga_de_datos___PDM.html** -> Result, loading/error, pull-to-refresh (adaptado a offline-first: el error NO borra la cache)
- **Guía_Room__RankeUCA__CP1_.html** -> Repository con interfaz, ViewModel con Factory, `stateIn(WhileSubscribed)`

## Decisiones que tome (justificacion para la defensa oral)
- **Un solo `MassiveVoteRepository` con interfaz** (como pide el rubric al 20%): lee de Room via Flow, sync con la API, y hace el POST del voto. La UI no ve la API en ningun lado.
- **DTOs separados** en `network/dto/`, entidades en `database/entities/`, modelos de UI en `model/`. Cada capa tiene su tipo, con mappers que aplanan el anidado (`toEntity`, `toModel`).
- **Write-through en el voto**: primero pega al POST; SOLO si la API devuelve 200, actualiza los conteos en Room. Si falla, Room no se toca. Esto es lo que pide el rubric al 100%.
- **La seleccion del usuario vive en el ViewModel** (`_selections: MutableStateFlow<Map<Int, Int>>`), no en el Composable. Rubric de arquitectura al 100%.
- **Ranking**: `LinearProgressIndicator` con progress proporcional a `votos/maxVotos`. Lo dice literalmente la pista del PDM3, no reinvento la rueda.
- **Resaltado del voto propio**: paso el `Map<Int, Int>` de la Pantalla 1 a la Pantalla 2 via el estado de navegacion. Simple, no necesita DataStore ni nada persistente porque el propio parcial dice "para ver si tu voto va ganando" (dura la sesion).
- **Navegacion**: mantengo el patron manual con `sealed class Screen` y `BackHandler` que ya usaba tu proyecto. El PDF solo pide que la navegacion funcione en ambos sentidos, no una libreria especifica.
- **Menu con 3 items** (Preguntas, Opciones, Voto masivo) como el wireframe. "Opciones" abre la lista de preguntas porque las opciones existen por pregunta.

---

# Archivos NUEVOS

## model/VoteItem.kt

```kotlin
package com.example.rankeuca2.model

data class VoteItem(
    val questionId: Int,
    val optionId: Int
)
```

## model/QuestionDetail.kt

Modelo de UI que junta la pregunta con sus opciones (distinto del `QuestionWithOptions` de Room, para no chocar nombres).

```kotlin
package com.example.rankeuca2.model

data class QuestionDetail(
    val id: Int,
    val title: String,
    val options: List<Option>
)
```

## network/dto/VoteDto.kt

```kotlin
package com.example.rankeuca2.network.dto

import kotlinx.serialization.Serializable

@Serializable
data class VoteRequestDto(
    val votes: List<VoteItemDto>
)

@Serializable
data class VoteItemDto(
    val questionId: Int,
    val optionId: Int
)

@Serializable
data class VoteResponseDto(
    val updated: List<UpdatedOptionDto>
)

@Serializable
data class UpdatedOptionDto(
    val id: Int,
    val questionId: Int,
    val votes: Int
)
```

## repository/MassiveVoteRepository.kt

```kotlin
package com.example.rankeuca2.repository

import com.example.rankeuca2.model.QuestionDetail
import com.example.rankeuca2.model.VoteItem
import kotlinx.coroutines.flow.Flow

interface MassiveVoteRepository {
    fun getQuestionsWithOptions(): Flow<List<QuestionDetail>>
    suspend fun syncQuestions(): Result<Unit>
    suspend fun submitVotes(votes: List<VoteItem>): Result<Unit>
}
```

## repository/MassiveVoteRepositoryImpl.kt

```kotlin
package com.example.rankeuca2.repository

import android.util.Log
import com.example.rankeuca2.database.dao.OptionDao
import com.example.rankeuca2.database.dao.QuestionDao
import com.example.rankeuca2.database.entities.toModel
import com.example.rankeuca2.model.QuestionDetail
import com.example.rankeuca2.model.VoteItem
import com.example.rankeuca2.network.KtorClient
import com.example.rankeuca2.network.dto.QuestionDto
import com.example.rankeuca2.network.dto.VoteItemDto
import com.example.rankeuca2.network.dto.VoteRequestDto
import com.example.rankeuca2.network.dto.VoteResponseDto
import com.example.rankeuca2.network.dto.toEntity
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class MassiveVoteRepositoryImpl(
    private val questionDao: QuestionDao,
    private val optionDao: OptionDao
) : MassiveVoteRepository {

    override fun getQuestionsWithOptions(): Flow<List<QuestionDetail>> {
        return questionDao.getQuestionsWithOptions().map { list ->
            list.map { qwo ->
                QuestionDetail(
                    id      = qwo.question.id,
                    title   = qwo.question.title,
                    options = qwo.options.map { it.toModel() }
                )
            }
        }
    }

    override suspend fun syncQuestions(): Result<Unit> {
        return try {
            val response: List<QuestionDto> = KtorClient.client
                .get("parcialtres/questions")
                .body()

            response.forEach { dto ->
                questionDao.insertQuestion(dto.toEntity())
                optionDao.insertOptions(dto.options.map { it.toEntity(dto.id) })
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("MassiveVoteRepositoryImpl", "Error al sincronizar: ${e.message}")
            Result.failure(e)
        }
    }

    override suspend fun submitVotes(votes: List<VoteItem>): Result<Unit> {
        return try {
            val requestBody = VoteRequestDto(
                votes = votes.map { VoteItemDto(questionId = it.questionId, optionId = it.optionId) }
            )
            val response: VoteResponseDto = KtorClient.client
                .post("parcialtres/votes") {
                    contentType(ContentType.Application.Json)
                    setBody(requestBody)
                }
                .body()

            response.updated.forEach { updated ->
                val existing = optionDao.getOptionById(updated.id)
                if (existing != null) {
                    optionDao.insertOption(existing.copy(votes = updated.votes))
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("MassiveVoteRepositoryImpl", "Error al enviar votos: ${e.message}")
            Result.failure(e)
        }
    }
}
```

## screens/MenuScreen.kt

```kotlin
package com.example.rankeuca2.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MenuScreen(
    onGoToQuestions: () -> Unit,
    onGoToOptions: () -> Unit,
    onGoToMassiveVote: () -> Unit
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        topBar = {
            TopAppBar(title = { Text("RankeUCA") })
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text  = "Menu principal",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            MenuItem(title = "Preguntas", onClick = onGoToQuestions)
            MenuItem(title = "Opciones", onClick = onGoToOptions)
            MenuItemHighlighted(
                title    = "Voto masivo",
                subtitle = "responder todas las preguntas",
                onClick  = onGoToMassiveVote
            )
        }
    }
}

@Composable
private fun MenuItem(title: String, onClick: () -> Unit) {
    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text     = title,
                style    = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector        = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint               = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MenuItemHighlighted(title: String, subtitle: String, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text       = title,
                        style      = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color      = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.primary)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text       = "NUEVO",
                            style      = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color      = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
                Text(
                    text  = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Icon(
                imageVector        = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint               = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}
```

Ojo: agregar el import `import androidx.compose.foundation.background` si no lo detecta solo Android Studio.

## screens/MassiveVoteViewModel.kt

```kotlin
package com.example.rankeuca2.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.rankeuca2.RankeUca2Application
import com.example.rankeuca2.model.QuestionDetail
import com.example.rankeuca2.model.VoteItem
import com.example.rankeuca2.repository.MassiveVoteRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MassiveVoteViewModel(
    private val massiveVoteRepository: MassiveVoteRepository
) : ViewModel() {

    val questions: StateFlow<List<QuestionDetail>> =
        massiveVoteRepository.getQuestionsWithOptions()
            .stateIn(
                scope        = viewModelScope,
                started      = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList()
            )

    private val _selections = MutableStateFlow<Map<Int, Int>>(emptyMap())
    val selections = _selections.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading = _loading.asStateFlow()

    private val _refreshing = MutableStateFlow(false)
    val refreshing = _refreshing.asStateFlow()

    private val _submitting = MutableStateFlow(false)
    val submitting = _submitting.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()

    private val _voteSuccess = MutableStateFlow(false)
    val voteSuccess = _voteSuccess.asStateFlow()

    init {
        syncQuestions(isRefresh = false)
    }

    fun syncQuestions(isRefresh: Boolean = true) {
        viewModelScope.launch {
            if (isRefresh) _refreshing.value = true else _loading.value = true
            _error.value = null

            val result = massiveVoteRepository.syncQuestions()
            if (result.isFailure) {
                _error.value = result.exceptionOrNull()?.message
            }

            if (isRefresh) _refreshing.value = false else _loading.value = false
        }
    }

    fun selectOption(questionId: Int, optionId: Int) {
        _selections.value = _selections.value.toMutableMap().apply {
            put(questionId, optionId)
        }
    }

    fun submitVotes() {
        val currentSelections = _selections.value
        val currentQuestions  = questions.value

        if (currentQuestions.isEmpty()) {
            _error.value = "No hay preguntas para votar"
            return
        }
        if (currentSelections.size != currentQuestions.size) {
            _error.value = "Falta elegir una opcion en cada pregunta"
            return
        }

        viewModelScope.launch {
            _submitting.value = true
            _error.value = null

            val voteItems = currentSelections.map { (qId, oId) ->
                VoteItem(questionId = qId, optionId = oId)
            }

            val result = massiveVoteRepository.submitVotes(voteItems)
            if (result.isSuccess) {
                _voteSuccess.value = true
            } else {
                _error.value = result.exceptionOrNull()?.message
            }

            _submitting.value = false
        }
    }

    fun resetVoteSuccess() {
        _voteSuccess.value = false
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as RankeUca2Application
                MassiveVoteViewModel(app.appProvider.provideMassiveVoteRepository())
            }
        }
    }
}
```

## screens/MassiveVoteScreen.kt

```kotlin
package com.example.rankeuca2.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PullToRefreshBox
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.rankeuca2.model.QuestionDetail

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MassiveVoteScreen(
    onBack: () -> Unit,
    onVoteSuccess: (selections: Map<Int, Int>) -> Unit,
    viewModel: MassiveVoteViewModel = viewModel(factory = MassiveVoteViewModel.Factory)
) {
    val questions   by viewModel.questions.collectAsStateWithLifecycle()
    val selections  by viewModel.selections.collectAsStateWithLifecycle()
    val loading     by viewModel.loading.collectAsStateWithLifecycle()
    val refreshing  by viewModel.refreshing.collectAsStateWithLifecycle()
    val submitting  by viewModel.submitting.collectAsStateWithLifecycle()
    val error       by viewModel.error.collectAsStateWithLifecycle()
    val voteSuccess by viewModel.voteSuccess.collectAsStateWithLifecycle()

    LaunchedEffect(voteSuccess) {
        if (voteSuccess) {
            onVoteSuccess(selections)
            viewModel.resetVoteSuccess()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        topBar = {
            TopAppBar(
                title = { Text("Voto masivo") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                modifier        = Modifier.fillMaxWidth(),
                color           = MaterialTheme.colorScheme.surface,
                shadowElevation = 8.dp
            ) {
                Button(
                    onClick  = { viewModel.submitVotes() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    enabled  = !submitting &&
                               questions.isNotEmpty() &&
                               selections.size == questions.size
                ) {
                    if (submitting) {
                        CircularProgressIndicator(
                            modifier    = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color       = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(Icons.Default.Send, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Votar")
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (error != null) {
                Text(
                    text     = "Aviso: $error",
                    style    = MaterialTheme.typography.bodySmall,
                    color    = MaterialTheme.colorScheme.error,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            if (loading && questions.isEmpty()) {
                Box(
                    modifier         = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else {
                PullToRefreshBox(
                    isRefreshing = refreshing,
                    onRefresh    = { viewModel.syncQuestions() },
                    modifier     = Modifier.fillMaxSize()
                ) {
                    LazyColumn(
                        modifier            = Modifier.fillMaxSize(),
                        contentPadding      = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        item {
                            Text(
                                text  = "Elegi una opcion por pregunta",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        items(items = questions, key = { it.id }) { question ->
                            QuestionVoteCard(
                                question         = question,
                                selectedOptionId = selections[question.id],
                                onSelect         = { optionId ->
                                    viewModel.selectOption(question.id, optionId)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuestionVoteCard(
    question: QuestionDetail,
    selectedOptionId: Int?,
    onSelect: (Int) -> Unit
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text       = question.title,
                style      = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(12.dp))
            question.options.forEach { option ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectable(
                            selected = selectedOptionId == option.id,
                            onClick  = { onSelect(option.id) }
                        )
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = selectedOptionId == option.id,
                        onClick  = { onSelect(option.id) }
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text  = option.name,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        }
    }
}
```

## screens/ResultsViewModel.kt

```kotlin
package com.example.rankeuca2.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.rankeuca2.RankeUca2Application
import com.example.rankeuca2.model.QuestionDetail
import com.example.rankeuca2.repository.MassiveVoteRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ResultsViewModel(
    private val massiveVoteRepository: MassiveVoteRepository
) : ViewModel() {

    val questions: StateFlow<List<QuestionDetail>> =
        massiveVoteRepository.getQuestionsWithOptions()
            .stateIn(
                scope        = viewModelScope,
                started      = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList()
            )

    private val _refreshing = MutableStateFlow(false)
    val refreshing = _refreshing.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()

    fun refreshResults() {
        viewModelScope.launch {
            _refreshing.value = true
            _error.value = null

            val result = massiveVoteRepository.syncQuestions()
            if (result.isFailure) {
                _error.value = result.exceptionOrNull()?.message
            }

            _refreshing.value = false
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as RankeUca2Application
                ResultsViewModel(app.appProvider.provideMassiveVoteRepository())
            }
        }
    }
}
```

## screens/ResultsScreen.kt

```kotlin
package com.example.rankeuca2.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PullToRefreshBox
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.rankeuca2.model.QuestionDetail

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultsScreen(
    mySelections: Map<Int, Int>,
    onNewVote: () -> Unit,
    viewModel: ResultsViewModel = viewModel(factory = ResultsViewModel.Factory)
) {
    val questions  by viewModel.questions.collectAsStateWithLifecycle()
    val refreshing by viewModel.refreshing.collectAsStateWithLifecycle()
    val error      by viewModel.error.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        topBar = { TopAppBar(title = { Text("Resultados") }) },
        bottomBar = {
            Surface(
                modifier        = Modifier.fillMaxWidth(),
                color           = MaterialTheme.colorScheme.surface,
                shadowElevation = 8.dp
            ) {
                OutlinedButton(
                    onClick  = onNewVote,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Text("Nuevo (volver a votar)")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (error != null) {
                Text(
                    text     = "Sin conexion, mostrando lo ultimo guardado: $error",
                    style    = MaterialTheme.typography.bodySmall,
                    color    = MaterialTheme.colorScheme.error,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            PullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh    = { viewModel.refreshResults() },
                modifier     = Modifier.fillMaxSize()
            ) {
                LazyColumn(
                    modifier            = Modifier.fillMaxSize(),
                    contentPadding      = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier          = Modifier.padding(bottom = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text  = "tu voto",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    items(items = questions, key = { it.id }) { question ->
                        RankingCard(
                            question   = question,
                            myOptionId = mySelections[question.id]
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RankingCard(
    question: QuestionDetail,
    myOptionId: Int?
) {
    val sortedOptions = question.options.sortedByDescending { it.votes }
    val maxVotes      = sortedOptions.maxOfOrNull { it.votes }?.coerceAtLeast(1) ?: 1

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text       = question.title,
                style      = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(12.dp))
            sortedOptions.forEach { option ->
                val isMyVote = option.id == myOptionId
                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                    Row(
                        modifier          = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text       = if (isMyVote) "* ${option.name}" else option.name,
                            style      = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isMyVote) FontWeight.Bold else FontWeight.Normal,
                            color      = if (isMyVote)
                                MaterialTheme.colorScheme.primary
                            else
                                MaterialTheme.colorScheme.onSurface,
                            modifier   = Modifier.weight(1f)
                        )
                        Text(
                            text       = option.votes.toString(),
                            style      = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { option.votes.toFloat() / maxVotes.toFloat() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color      = if (isMyVote)
                            MaterialTheme.colorScheme.primary
                        else
                            MaterialTheme.colorScheme.secondary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
            }
        }
    }
}
```

---

# Archivos MODIFICADOS

## database/dao/OptionDao.kt (agregar 1 metodo)

Al archivo de la base (que ya tiene `insertOptions`, etc.), agregas:

```kotlin
@Query("SELECT * FROM options WHERE id = :id LIMIT 1")
suspend fun getOptionById(id: Int): OptionEntity?
```

## AppProvider.kt (reemplazar completo)

```kotlin
package com.example.rankeuca2

import android.content.Context
import com.example.rankeuca2.database.AppDatabase
import com.example.rankeuca2.repository.MassiveVoteRepository
import com.example.rankeuca2.repository.MassiveVoteRepositoryImpl
import com.example.rankeuca2.repository.OptionRepository
import com.example.rankeuca2.repository.OptionRepositoryImpl
import com.example.rankeuca2.repository.QuestionRepository
import com.example.rankeuca2.repository.QuestionRepositoryImpl

class AppProvider(context: Context) {

    private val appDatabase = AppDatabase.getDatabase(context)

    private val questionDao = appDatabase.questionDao()
    private val optionDao   = appDatabase.optionDao()

    private val questionRepository: QuestionRepository =
        QuestionRepositoryImpl(questionDao, optionDao)

    private val optionRepository: OptionRepository =
        OptionRepositoryImpl(optionDao)

    private val massiveVoteRepository: MassiveVoteRepository =
        MassiveVoteRepositoryImpl(questionDao, optionDao)

    fun provideQuestionRepository(): QuestionRepository = questionRepository

    fun provideOptionRepository(): OptionRepository = optionRepository

    fun provideMassiveVoteRepository(): MassiveVoteRepository = massiveVoteRepository
}
```

## MainActivity.kt (reemplazar completo)

```kotlin
package com.example.rankeuca2

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.rankeuca2.screens.MassiveVoteScreen
import com.example.rankeuca2.screens.MenuScreen
import com.example.rankeuca2.screens.OptionsScreen
import com.example.rankeuca2.screens.QuestionsScreen
import com.example.rankeuca2.screens.ResultsScreen
import com.example.rankeuca2.ui.theme.RankeUca2Theme

sealed class Screen {
    object Menu : Screen()
    object Questions : Screen()
    data class Options(val questionId: Int) : Screen()
    object MassiveVote : Screen()
    data class Results(val selections: Map<Int, Int>) : Screen()
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RankeUca2Theme {
                var current by remember { mutableStateOf<Screen>(Screen.Menu) }

                when (val screen = current) {
                    is Screen.Menu -> {
                        MenuScreen(
                            onGoToQuestions   = { current = Screen.Questions },
                            onGoToOptions     = { current = Screen.Questions },
                            onGoToMassiveVote = { current = Screen.MassiveVote }
                        )
                    }
                    is Screen.Questions -> {
                        BackHandler { current = Screen.Menu }
                        QuestionsScreen(
                            onQuestionClick = { id -> current = Screen.Options(id) }
                        )
                    }
                    is Screen.Options -> {
                        BackHandler { current = Screen.Questions }
                        OptionsScreen(questionId = screen.questionId)
                    }
                    is Screen.MassiveVote -> {
                        BackHandler { current = Screen.Menu }
                        MassiveVoteScreen(
                            onBack        = { current = Screen.Menu },
                            onVoteSuccess = { selections ->
                                current = Screen.Results(selections)
                            }
                        )
                    }
                    is Screen.Results -> {
                        BackHandler { current = Screen.MassiveVote }
                        ResultsScreen(
                            mySelections = screen.selections,
                            onNewVote    = { current = Screen.MassiveVote }
                        )
                    }
                }
            }
        }
    }
}
```

---

# Commits sugeridos (Git Flow)

El rubric pide "un commit final que represente el estado entregado". Yo sugiero hacer varios pequenos para mostrar el trabajo real:

```
git add . && git commit -m "feat: base offline-first con Ktor y sync API"
git add . && git commit -m "feat: repositorio de voto masivo con interfaz + DTOs"
git add . && git commit -m "feat: menu principal con opcion voto masivo"
git add . && git commit -m "feat: pantalla de voto masivo con seleccion por pregunta"
git add . && git commit -m "feat: pantalla de resultados con ranking y barras proporcionales"
git add . && git commit -m "feat: navegacion completa entre menu, votos y resultados"
git add . && git commit -m "chore: entrega final parcial 3 rankeuca voto masivo"
```

---

# Checklist final (contra el rubric del PDM3)

- [x] **Cuestionario y voto masivo (20%)**: preguntas sin conteos, radio por pregunta, un solo boton "Votar", pull to refresh, habilita resultados al votar bien.
- [x] **Resultados: ranking, grafica, tu voto (20%)**: `sortedByDescending { it.votes }`, `LinearProgressIndicator` proporcional, `isMyVote` resaltado, pull to refresh.
- [x] **Offline-first y persistencia (25%)**: UI lee de Room via Flow (`stateIn`), `syncQuestions` hace upsert (REPLACE), voto write-through (POST -> update Room), error NO borra cache (el `_error` es un canal aparte).
- [x] **Arquitectura y patrones (20%)**: seleccion vive en ViewModel, `MassiveVoteRepository` con interfaz, DTOs en `network/dto/` separados de `database/entities/` y `model/`, mappers aplanan el anidado.
- [ ] **Defensa oral (15%)**: eso depende de vos. La justificacion de cada decision esta en el bloque "Decisiones que tome" arriba.

# Para la defensa oral, aprendete estas 3 respuestas

**"Por que Room es la fuente de verdad?"**
Porque la UI observa un `Flow` que emite cada vez que la tabla cambia. La API solo escribe a Room; nunca le habla a la pantalla directo. Asi la app funciona sin red mostrando lo ultimo que se guardo, y la pantalla se actualiza sola cuando llegan datos nuevos.

**"Que es write-through en el voto?"**
Que primero llamo al POST de la API. Si la API responde 200, recien ahi actualizo Room con los nuevos conteos que me devolvio. Si falla, Room no se toca y la UI queda como estaba. Nunca actualizo local sin confirmacion del servidor.

**"Por que un repositorio nuevo si ya tenias `QuestionRepository`?"**
Porque el voto masivo es una responsabilidad distinta: manda una lista de votos y espera una respuesta con conteos actualizados. `QuestionRepository` es CRUD local + sync; `MassiveVoteRepository` es cuestionario + POST de votos. Separarlos deja cada interfaz enfocada en una cosa (single responsibility).
