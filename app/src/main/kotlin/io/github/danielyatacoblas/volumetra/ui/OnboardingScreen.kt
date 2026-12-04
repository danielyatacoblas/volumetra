package io.github.danielyatacoblas.volumetra.ui

import androidx.annotation.StringRes
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.danielyatacoblas.volumetra.R
import io.github.danielyatacoblas.volumetra.designsystem.IsoBoxIllustration
import io.github.danielyatacoblas.volumetra.designsystem.Overline
import io.github.danielyatacoblas.volumetra.designsystem.PrimaryButton
import io.github.danielyatacoblas.volumetra.designsystem.VSpace
import io.github.danielyatacoblas.volumetra.designsystem.VolumetraTheme
import kotlinx.coroutines.launch

private data class Page(
    @param:StringRes val overline: Int,
    @param:StringRes val title: Int,
    @param:StringRes val body: Int,
    val tape: Boolean
)

private val Pages = listOf(
    Page(R.string.onboarding_1_overline, R.string.onboarding_1_title, R.string.onboarding_1_body, tape = true),
    Page(R.string.onboarding_2_overline, R.string.onboarding_2_title, R.string.onboarding_2_body, tape = false),
    Page(R.string.onboarding_3_overline, R.string.onboarding_3_title, R.string.onboarding_3_body, tape = false)
)

/** Three-page onboarding with the brand illustration; the lines draw in on each page. */
@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val pager = rememberPagerState { Pages.size }
    val scope = rememberCoroutineScope()
    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(VolumetraTheme.colors.surface, VolumetraTheme.colors.background)))
            .safeDrawingPadding()
            .padding(VSpace.xl)
            .testTag("onboarding")
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.brand_overline),
                style = MaterialTheme.typography.labelSmall,
                color = VolumetraTheme.colors.accent,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onDone) {
                Text(stringResource(R.string.onboarding_skip), color = VolumetraTheme.colors.textSecondary)
            }
        }
        HorizontalPager(pager, Modifier.weight(1f)) { index ->
            val page = Pages[index]
            val progress = remember { Animatable(0f) }
            LaunchedEffect(pager.currentPage == index) {
                if (pager.currentPage == index) {
                    progress.snapTo(0f)
                    progress.animateTo(1f, tween(1400))
                }
            }
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                Box(Modifier.fillMaxWidth().height(300.dp), contentAlignment = Alignment.Center) {
                    IsoBoxIllustration(
                        Modifier.size(280.dp),
                        progress = if (page.tape) 0f else progress.value,
                        crossedTape = page.tape
                    )
                }
                Spacer(Modifier.height(VSpace.xl))
                Overline(stringResource(page.overline), color = VolumetraTheme.colors.accent)
                Text(
                    stringResource(page.title),
                    style = MaterialTheme.typography.displayMedium,
                    color = VolumetraTheme.colors.textPrimary,
                    modifier = Modifier.padding(top = VSpace.s)
                )
                Text(
                    stringResource(page.body),
                    style = MaterialTheme.typography.bodyLarge,
                    color = VolumetraTheme.colors.textSecondary,
                    modifier = Modifier.padding(top = VSpace.m)
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(horizontalArrangement = Arrangement.spacedBy(VSpace.s), modifier = Modifier.weight(1f)) {
                repeat(Pages.size) { i ->
                    val active = i == pager.currentPage
                    Box(
                        Modifier
                            .animateContentSize()
                            .height(6.dp)
                            .width(if (active) 28.dp else 6.dp)
                            .background(
                                if (active) VolumetraTheme.colors.accent else VolumetraTheme.colors.surfaceVariant,
                                RoundedCornerShape(3.dp)
                            )
                    )
                }
            }
            val last = pager.currentPage == Pages.lastIndex
            PrimaryButton(
                stringResource(if (last) R.string.onboarding_start else R.string.onboarding_next),
                onClick = { if (last) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
                modifier = Modifier.testTag("onboarding-next")
            )
        }
    }
}
