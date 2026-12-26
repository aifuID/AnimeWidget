package com.aifu.animewidget

object WeatherIcons {
    fun resForCode(code: Int): Int = when (code) {
        0 -> R.drawable.ic_weather_sun
        1 -> R.drawable.ic_weather_cloud_sun
        2 -> R.drawable.ic_weather_cloud
        3, 45, 48 -> R.drawable.ic_weather_fog
        51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> R.drawable.ic_weather_rain
        71, 73, 75, 77, 85, 86 -> R.drawable.ic_weather_snow
        95, 96, 99 -> R.drawable.ic_weather_storm
        else -> R.drawable.ic_weather_cloud
    }
    fun tintForCode(code: Int): Int = when (code) {
        0 -> 0xFFFFD54F.toInt()
        1 -> 0xFFFFE082.toInt()
        51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> 0xFF80CBC4.toInt()
        71, 73, 75, 77, 85, 86 -> 0xFFFFFFFF.toInt()
        95, 96, 99 -> 0xFFFFB4AB.toInt()
        else -> 0xFFFFFFFF.toInt()
    }
}
