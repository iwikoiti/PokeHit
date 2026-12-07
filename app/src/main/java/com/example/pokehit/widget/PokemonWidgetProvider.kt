package com.example.pokehit.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.widget.RemoteViews
import com.example.pokehit.MainActivity
import com.example.pokehit.R
import com.example.pokehit.api.ApiResult
import com.example.pokehit.model.DetailedPokemon
import com.example.pokehit.model.toPokemonDisplayName
import com.example.pokehit.repository.PokemonRepository
import com.example.pokehit.repository.SettingsRepository
import com.example.pokehit.repository.WidgetContentMode
import com.example.pokehit.repository.WidgetUpdateInterval
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import kotlin.random.Random

/**
 * Виджет главного экрана.
 *
 * Показывает либо случайного покемона, либо случайного покемона из избранного —
 * режим берётся из [SettingsRepository] (экран «Настройки»).
 *
 * Периодичность автообновления тоже задаётся в настройках
 * ([WidgetUpdateInterval]) и реализуется через [AlarmManager]:
 * системный `updatePeriodMillis` статичен и не умеет «нет обновления»,
 * поэтому в `res/xml/pokemon_widget_info.xml` он выставлен в 0.
 * Ручная кнопка обновления работает независимо от настройки.
 */
@AndroidEntryPoint
class PokemonWidgetProvider : AppWidgetProvider() {

    @Inject
    lateinit var repository: PokemonRepository

    @Inject
    lateinit var settingsRepository: SettingsRepository

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        if (appWidgetIds.isEmpty()) return

        // goAsync даёт время досчитать данные после выхода из onUpdate.
        // Общий таймаут ограничен, чтобы не поймать ANR на медленной сети.
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val views = withTimeoutOrNull(UPDATE_TIMEOUT_MS) {
                    buildRemoteViews(context)
                } ?: buildFallbackViews(context)

                appWidgetIds.forEach { widgetId ->
                    appWidgetManager.updateAppWidget(widgetId, views)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        // super обязателен всегда: в сгенерированном Hilt-классе именно здесь
        // происходит инъекция зависимостей перед обработкой действия.
        super.onReceive(context, intent)

        when (intent.action) {
            ACTION_REFRESH -> {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(
                    ComponentName(context, PokemonWidgetProvider::class.java)
                )
                if (ids.isNotEmpty()) {
                    onUpdate(context, manager, ids)
                }
            }

            // После перезагрузки и обновления приложения будильники сбрасываются —
            // восстанавливаем расписание из сохранённых настроек.
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> schedulePeriodicUpdates(
                context,
                settingsRepository.settings.value.widgetUpdateInterval
            )
        }
    }

    private suspend fun buildRemoteViews(context: Context): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_pokemon)
        val mode = settingsRepository.settings.value.widgetContentMode

        when (val payload = loadPokemon(mode)) {
            is WidgetPayload.Pokemon -> {
                val pokemon = payload.data
                views.setTextViewText(
                    R.id.widget_name,
                    pokemon.basicInfo.name.toPokemonDisplayName()
                )
                // То же изображение, что и на карточке покемона: официальный арт,
                // а не HOME-рендер (он выглядит как 3D-модель).
                val imageUrl = pokemon.basicInfo.imageUrl
                val bitmap = loadBitmap(imageUrl)
                if (bitmap != null) {
                    views.setImageViewBitmap(R.id.widget_image, bitmap)
                } else {
                    views.setImageViewResource(R.id.widget_image, R.mipmap.ic_launcher)
                }
                // Тап по картинке ведёт сразу на экран этого покемона.
                views.setOnClickPendingIntent(
                    R.id.widget_image,
                    detailIntent(context, pokemon.basicInfo.id)
                )
            }

            WidgetPayload.NoFavorites -> {
                views.setTextViewText(
                    R.id.widget_name,
                    context.getString(R.string.widget_no_favorites)
                )
                views.setImageViewResource(R.id.widget_image, R.mipmap.ic_launcher)
                views.setOnClickPendingIntent(R.id.widget_image, openAppIntent(context))
            }

            WidgetPayload.Failed -> {
                views.setTextViewText(
                    R.id.widget_name,
                    context.getString(R.string.widget_error)
                )
                views.setImageViewResource(R.id.widget_image, R.mipmap.ic_launcher)
                views.setOnClickPendingIntent(R.id.widget_image, openAppIntent(context))
            }
        }

        views.setOnClickPendingIntent(R.id.widget_root, openAppIntent(context))
        views.setOnClickPendingIntent(R.id.widget_refresh, refreshIntent(context))
        return views
    }

    /** Что показать, если сеть не ответила за [UPDATE_TIMEOUT_MS]. */
    private fun buildFallbackViews(context: Context): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_pokemon)
        views.setTextViewText(R.id.widget_name, context.getString(R.string.widget_error))
        views.setImageViewResource(R.id.widget_image, R.mipmap.ic_launcher)
        views.setOnClickPendingIntent(R.id.widget_image, openAppIntent(context))
        views.setOnClickPendingIntent(R.id.widget_root, openAppIntent(context))
        views.setOnClickPendingIntent(R.id.widget_refresh, refreshIntent(context))
        return views
    }

    private suspend fun loadPokemon(mode: WidgetContentMode): WidgetPayload = when (mode) {
        WidgetContentMode.RANDOM -> {
            repeat(LOAD_ATTEMPTS) {
                val randomId = Random.nextInt(MIN_POKEMON_ID, MAX_POKEMON_ID + 1)
                when (val result = repository.loadPokemonDetails(randomId)) {
                    is ApiResult.Success -> return WidgetPayload.Pokemon(result.data)
                    is ApiResult.Error -> Unit // пробуем ещё раз с другим id
                }
            }
            WidgetPayload.Failed
        }

        WidgetContentMode.FAVORITES -> {
            val favorites = runCatching { repository.getFavoritesFlow().first() }
                .getOrDefault(emptySet())
            if (favorites.isEmpty()) {
                WidgetPayload.NoFavorites
            } else {
                when (val result = repository.loadPokemonDetails(favorites.random())) {
                    is ApiResult.Success -> WidgetPayload.Pokemon(result.data)
                    is ApiResult.Error -> WidgetPayload.Failed
                }
            }
        }
    }

    private suspend fun loadBitmap(url: String): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = NETWORK_TIMEOUT_MS
                readTimeout = NETWORK_TIMEOUT_MS
            }
            val bytes = connection.inputStream.use { it.readBytes() }
            connection.disconnect()
            if (bytes.isEmpty()) null else decodeScaled(bytes)
        }.getOrNull()
    }

    /**
     * Картинки покемонов большие (512+ px), а RemoteViews не умеет передавать
     * Bitmap больше ~1 МБ. Сначала уменьшаем через inSampleSize (дешёвое
     * декодирование), затем подгоняем точный размер через createScaledBitmap.
     */
    private fun decodeScaled(bytes: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        while (bounds.outWidth / sampleSize > MAX_IMAGE_SIZE * 2 ||
            bounds.outHeight / sampleSize > MAX_IMAGE_SIZE * 2
        ) {
            sampleSize *= 2
        }

        val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return null

        val maxSide = maxOf(decoded.width, decoded.height)
        if (maxSide <= MAX_IMAGE_SIZE) return decoded

        val scale = MAX_IMAGE_SIZE.toFloat() / maxSide
        val scaled = Bitmap.createScaledBitmap(
            decoded,
            (decoded.width * scale).toInt().coerceAtLeast(1),
            (decoded.height * scale).toInt().coerceAtLeast(1),
            true
        )
        if (scaled !== decoded) decoded.recycle()
        return scaled
    }

    private fun openAppIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            REQUEST_OPEN_APP,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /**
     * Открывает приложение сразу на экране конкретного покемона.
     * requestCode уникален для каждого id, иначе PendingIntent-ы
     * с одинаковым requestCode перетирают друг друга вместе с extra.
     */
    private fun detailIntent(context: Context, pokemonId: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_POKEMON_ID, pokemonId)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            REQUEST_DETAIL_BASE + pokemonId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun refreshIntent(context: Context): PendingIntent {
        val intent = Intent(context, PokemonWidgetProvider::class.java)
            .setAction(ACTION_REFRESH)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_REFRESH,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private sealed interface WidgetPayload {
        data class Pokemon(val data: DetailedPokemon) : WidgetPayload
        data object NoFavorites : WidgetPayload
        data object Failed : WidgetPayload
    }

    companion object {
        const val ACTION_REFRESH = "com.example.pokehit.widget.ACTION_REFRESH"

        private const val REQUEST_OPEN_APP = 100
        private const val REQUEST_REFRESH = 101
        private const val REQUEST_ALARM = 102
        // requestCode = REQUEST_DETAIL_BASE + pokemonId, диапазон 1000..2025
        private const val REQUEST_DETAIL_BASE = 1000

        // Национальный декс 1..1025 (поколения I–IX), дыр в нумерации нет.
        private const val MIN_POKEMON_ID = 1
        private const val MAX_POKEMON_ID = 1025

        private const val LOAD_ATTEMPTS = 3

        /**
         * 360 px — компромисс: картинка заметно крупнее прежних 320 px,
         * но ARGB_8888 360×360 ≈ 0.5 МБ и не пробивает лимит транзакции
         * RemoteViews (~1 МБ).
         */
        private const val MAX_IMAGE_SIZE = 360
        private const val NETWORK_TIMEOUT_MS = 5_000
        private const val UPDATE_TIMEOUT_MS = 9_000L

        /** Просит систему перерисовать все экземпляры виджета. */
        fun requestUpdate(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, PokemonWidgetProvider::class.java)
            )
            if (ids.isEmpty()) return

            val intent = Intent(context, PokemonWidgetProvider::class.java)
                .setAction(ACTION_REFRESH)
            context.sendBroadcast(intent)
        }

        /**
         * Перестраивает периодические обновления под выбранный в настройках интервал.
         * Старый будильник всегда отменяется, поэтому метод идемпотентен.
         */
        fun schedulePeriodicUpdates(context: Context, interval: WidgetUpdateInterval) {
            val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
            val pendingIntent = alarmPendingIntent(context)

            alarmManager.cancel(pendingIntent)
            if (interval == WidgetUpdateInterval.NONE) return

            alarmManager.setInexactRepeating(
                AlarmManager.RTC,
                System.currentTimeMillis() + interval.intervalMillis,
                interval.intervalMillis,
                pendingIntent
            )
        }

        private fun alarmPendingIntent(context: Context): PendingIntent {
            val intent = Intent(context, PokemonWidgetProvider::class.java)
                .setAction(ACTION_REFRESH)
            return PendingIntent.getBroadcast(
                context,
                REQUEST_ALARM,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
