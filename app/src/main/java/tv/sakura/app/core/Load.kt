package tv.sakura.app.core

import androidx.compose.runtime.Immutable
import tv.sakura.app.core.network.userMessage

/** The state of something loaded from the network. */
@Immutable
sealed interface Load<out T> {
    data object Loading : Load<Nothing>
    data class Ready<T>(val data: T) : Load<T>
    data class Failed(val message: String) : Load<Nothing>

    val dataOrNull: T? get() = (this as? Ready<T>)?.data
}

fun <T> Result<T>.toLoad(): Load<T> = fold(
    onSuccess = { Load.Ready(it) },
    onFailure = { Load.Failed(it.userMessage) },
)
