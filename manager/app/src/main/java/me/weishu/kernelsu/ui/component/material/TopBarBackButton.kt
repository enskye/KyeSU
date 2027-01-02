package me.weishu.kernelsu.ui.component.material

import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import me.weishu.kernelsu.R

@Composable
fun TopBarBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String = stringResource(R.string.navigate_back),
) {
    IconButton(
        modifier = modifier,
        onClick = onClick,
    ) {
        SymbolIcon(
            symbol = RoundedSymbol.ArrowBack,
            contentDescription = contentDescription,
        )
    }
}
