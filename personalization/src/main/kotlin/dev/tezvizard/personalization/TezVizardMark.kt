package dev.tezvizard.personalization

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource

@Composable
fun TezVizardMark(modifier: Modifier = Modifier) {
    Image(painterResource(R.drawable.tezvizard_logo), contentDescription = null, modifier = modifier)
}
