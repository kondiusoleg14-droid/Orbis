Toggle("JavaScript", Prefs.javascript) { Prefs.javascript = it; Prefs.save() }
        Text("Размер текста: ${Prefs.textZoom}%", color = MaterialTheme.colorScheme.onBackground)
        Slider(
            value = Prefs.textZoom.toFloat(),
            onValueChange = { Prefs.textZoom = (it / 10).toInt() * 10 },
            onValueChangeFinished = { Prefs.save() },
            valueRange = 50f..200f,
        )
    }
}

@Composable
private fun Section(title: String) {
    Text(
        title, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 18.dp, bottom = 6.dp),
    )
}

@Composable
private fun Toggle(label: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = MaterialTheme.colorScheme.onBackground)
        Switch(checked = value, onCheckedChange = onChange)
    }
}
