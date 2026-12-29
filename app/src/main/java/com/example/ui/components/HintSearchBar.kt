package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.ui.theme.CreamGoldSelected
import com.example.ui.theme.DarkPetrolGreen
import com.example.ui.theme.DarkTextOnGold
import com.example.ui.theme.HeroGoldTitle
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SandGoldBackground
import com.example.ui.theme.SkyBlueBorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min

/**
 * نتيجة اقتراح البحث.
 */
data class SearchSuggestion<T>(
    val item: T,
    val score: Int,
    val matchedHint: String
)

/**
 * توحيد صيغ الأحرف العربية قبل المقارنة.
 */
object ArabicSearchNormalizer {

    private val diacriticsRegex = Regex("[\\u064B-\\u065F\\u0670]")
    private val whitespaceRegex = Regex("\\s+")

    fun normalize(input: String): String {
        return input
            .lowercase()
            .replace(diacriticsRegex, "")
            .replace('أ', 'ا')
            .replace('إ', 'ا')
            .replace('آ', 'ا')
            .replace('ى', 'ي')
            .replace('ة', 'ه')
            .replace('ؤ', 'و')
            .replace('ئ', 'ي')
            .replace(whitespaceRegex, " ")
            .trim()
    }
}

/**
 * محرك ترتيب نتائج البحث.
 */
object SearchHintEngine {

    fun scoreQuery(
        query: String,
        candidates: List<String>
    ): Pair<Int, String>? {
        val normalizedQuery = ArabicSearchNormalizer.normalize(query)
        if (normalizedQuery.isEmpty()) return null

        var bestScore = 0
        var bestCandidate = ""

        for (rawCandidate in candidates) {
            val candidate = ArabicSearchNormalizer.normalize(rawCandidate)
            if (candidate.isEmpty()) continue

            val score = when {
                candidate == normalizedQuery -> 1000

                candidate.startsWith(normalizedQuery) ->
                    850 - min(candidate.length - normalizedQuery.length, 100)

                candidate.split(' ').any { it.startsWith(normalizedQuery) } ->
                    750

                candidate.contains(normalizedQuery) ->
                    600 - min(candidate.indexOf(normalizedQuery), 100)

                else -> {
                    val distance = levenshteinDistance(
                        normalizedQuery,
                        candidate
                    )

                    val maxLength = max(
                        normalizedQuery.length,
                        candidate.length
                    ).coerceAtLeast(1)

                    val similarity =
                        1f - (distance.toFloat() / maxLength.toFloat())

                    if (similarity >= 0.45f) {
                        (similarity * 450).toInt()
                    } else {
                        0
                    }
                }
            }

            if (score > bestScore) {
                bestScore = score
                bestCandidate = rawCandidate
            }
        }

        return if (bestScore > 0) {
            bestScore to bestCandidate
        } else {
            null
        }
    }

    fun <T> rankClosest(
        query: String,
        items: List<T>,
        limit: Int = 8,
        fieldsSelector: (T) -> List<String>
    ): List<SearchSuggestion<T>> {
        val trimmedQuery = query.trim()
        if (trimmedQuery.isEmpty() || limit <= 0) {
            return emptyList()
        }

        return items.mapNotNull { item ->
            val result = scoreQuery(
                query = trimmedQuery,
                candidates = fieldsSelector(item)
            ) ?: return@mapNotNull null

            SearchSuggestion(
                item = item,
                score = result.first,
                matchedHint = result.second
            )
        }
            .sortedByDescending { it.score }
            .take(limit)
    }

    private fun levenshteinDistance(
        first: String,
        second: String
    ): Int {
        if (first == second) return 0
        if (first.isEmpty()) return second.length
        if (second.isEmpty()) return first.length

        val previousRow = IntArray(second.length + 1) { it }
        val currentRow = IntArray(second.length + 1)

        for (i in 1..first.length) {
            currentRow[0] = i

            for (j in 1..second.length) {
                val substitutionCost =
                    if (first[i - 1] == second[j - 1]) 0 else 1

                currentRow[j] = min(
                    min(
                        currentRow[j - 1] + 1,
                        previousRow[j] + 1
                    ),
                    previousRow[j - 1] + substitutionCost
                )
            }

            for (j in previousRow.indices) {
                previousRow[j] = currentRow[j]
            }
        }

        return previousRow[second.length]
    }
}

/**
 * شريط البحث مطابق تماماً لإطار "آخر الإعلانات" (الحجم، الشكل، البريق، والعدسة الفسفورية).
 */
@Composable
fun <T> HintSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    allItems: List<T>,
    itemTitle: (T) -> String,
    itemSubtitle: (T) -> String = { "" },
    fieldsSelector: (T) -> List<String>,
    onResultClick: (T) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "ابحث..."
) {
    var suggestions by remember {
        mutableStateOf<List<SearchSuggestion<T>>>(emptyList())
    }
    var dismissedForQuery by remember { mutableStateOf<String?>(null) }
    var suggestionBatchId by remember { mutableIntStateOf(0) }
    var handledBatchId by remember { mutableIntStateOf(-1) }
    val currentQuery by rememberUpdatedState(query)

    if (query != dismissedForQuery && dismissedForQuery != null) {
        dismissedForQuery = null
    }

    LaunchedEffect(query, allItems, fieldsSelector) {
        val requestedQuery = query
        if (requestedQuery.isBlank() || requestedQuery == dismissedForQuery) {
            suggestions = emptyList()
            return@LaunchedEffect
        }

        delay(160)

        val rankedResults = withContext(Dispatchers.Default) {
            SearchHintEngine.rankClosest(
                query = requestedQuery,
                items = allItems,
                limit = 6,
                fieldsSelector = fieldsSelector
            )
        }

        currentCoroutineContext().ensureActive()
        if (currentQuery == requestedQuery && dismissedForQuery != requestedQuery) {
            suggestions = rankedResults
            suggestionBatchId++
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    var isResumed by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ ->
            isResumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val shimmerProgress = if (isResumed) {
        val transition = rememberInfiniteTransition(label = "hint_search_frame_shine")
        val animated by transition.animateFloat(
            initialValue = -0.35f,
            targetValue = 1.35f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "hint_search_frame_shine_pos",
        )
        animated
    } else {
        -1f
    }

    Column(
        modifier = modifier.fillMaxWidth()
    ) {
        // Framed search container matching LatestAdsCategoryFrame exactly in size (60.dp), shape, border, and shimmer
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .shadow(
                    elevation = 6.dp,
                    shape = RoundedCornerShape(14.dp),
                    ambientColor = HeroGoldTitle.copy(alpha = 0.55f),
                    spotColor = SkyBlueBorder.copy(alpha = 0.45f),
                ),
            contentAlignment = Alignment.Center,
        ) {
            // Luminous enamel backing inside the extracted frame opening
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .padding(horizontal = 9.dp, vertical = 8.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                CreamGoldSelected,
                                PureWhite.copy(alpha = 0.9f),
                                CreamGoldSelected,
                                SandGoldBackground.copy(alpha = 0.55f),
                            )
                        )
                    ),
            )

            // Extracted ornate golden & glossy metallic blue frame (identical to LatestAdsCategoryFrame)
            Image(
                painter = painterResource(id = R.drawable.bg_latest_ads_frame),
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.matchParentSize(),
            )

            // Subtle animated diagonal sheen gliding across the glossy frame
            if (shimmerProgress >= -0.3f) {
                Canvas(
                    modifier = Modifier
                        .matchParentSize()
                        .clip(RoundedCornerShape(14.dp)),
                ) {
                    val bandWidth = size.width * 0.22f
                    val skew = size.height * 0.55f
                    val x = size.width * shimmerProgress
                    val path = Path().apply {
                        moveTo(x, 0f)
                        lineTo(x + bandWidth, 0f)
                        lineTo(x + bandWidth - skew, size.height)
                        lineTo(x - skew, size.height)
                        close()
                    }
                    drawPath(
                        path = path,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                PureWhite.copy(alpha = 0.34f),
                                HeroGoldTitle.copy(alpha = 0.22f),
                                Color.Transparent,
                            ),
                            start = Offset(x, 0f),
                            end = Offset(x + bandWidth, size.height * 0.3f),
                        ),
                    )
                }
            }

            // Input field with phosphorescent neon search lens (عدسة البحث الفسفورية الواضحة)
            BasicTextField(
                value = query,
                onValueChange = { nextQuery ->
                    dismissedForQuery = null
                    if (nextQuery.isBlank()) {
                        suggestions = emptyList()
                    }
                    onQueryChange(nextQuery)
                },
                singleLine = true,
                textStyle = TextStyle(
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = DarkTextOnGold,
                    textAlign = TextAlign.Start
                ),
                cursorBrush = SolidColor(DarkPetrolGreen),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .testTag("hint_search_input"),
                decorationBox = { innerTextField ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Clear phosphorescent neon search lens icon
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "بحث",
                            tint = Color(0xFF39FF14), // Phosphorescent neon fluorescent green (أخضر فسفوري مضيء)
                            modifier = Modifier
                                .size(24.dp)
                                .shadow(6.dp, CircleShape, spotColor = Color(0xFF39FF14))
                        )

                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (query.isEmpty()) {
                                Text(
                                    text = placeholder,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = DarkTextOnGold.copy(alpha = 0.7f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            innerTextField()
                        }

                        if (query.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    dismissedForQuery = null
                                    suggestions = emptyList()
                                    onQueryChange("")
                                },
                                modifier = Modifier
                                    .size(32.dp)
                                    .testTag("hint_search_clear_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Clear,
                                    contentDescription = "مسح",
                                    tint = DarkPetrolGreen,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            )
        }

        if (suggestions.isNotEmpty() && query.isNotBlank()) {
            val activeBatchId = suggestionBatchId
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .testTag("hint_search_suggestions_card"),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(
                    defaultElevation = 4.dp
                )
            ) {
                Column {
                    suggestions.forEachIndexed { index, entry ->
                        val title = itemTitle(entry.item)
                        val subtitle = itemSubtitle(entry.item)

                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable {
                                    if (handledBatchId != activeBatchId) {
                                        handledBatchId = activeBatchId
                                        dismissedForQuery = query
                                        suggestions = emptyList()
                                        onResultClick(entry.item)
                                    }
                                }
                                .padding(
                                    horizontal = 12.dp,
                                    vertical = 8.dp
                                )
                                .testTag("hint_search_suggestion_$index")
                        ) {
                            if (maxWidth >= 240.dp) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )

                                        if (subtitle.isNotBlank()) {
                                            Text(
                                                text = subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    Text(
                                        text = "تلميح: ${entry.matchedHint}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(start = 8.dp)
                                    )
                                }
                            } else {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    if (subtitle.isNotBlank()) {
                                        Text(
                                            text = subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Text(
                                        text = "تلميح: ${entry.matchedHint}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        if (index < suggestions.lastIndex) {
                            HorizontalDivider(thickness = 0.5.dp)
                        }
                    }
                }
            }
        }
    }
}
