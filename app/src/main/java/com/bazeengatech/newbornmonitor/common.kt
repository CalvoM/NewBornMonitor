package com.bazeengatech.newbornmonitor

import android.annotation.SuppressLint
import androidx.room.TypeConverter
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

class Converters {
    private val formatter = DateTimeFormatter.ISO_LOCAL_DATE_TIME

    @TypeConverter
    fun fromTimestamp(value: String?): LocalDateTime? {
        return value?.let { LocalDateTime.parse(it, formatter) }
    }

    @TypeConverter
    fun dateToTimestamp(date: LocalDateTime?): String? {
        return date?.format(formatter)
    }
}
@SuppressLint("DefaultLocale")
fun Long.formatTime(): String {
    val hours = this / 3600
    val minutes = (this % 3600) / 60
    val remainingSeconds = this % 60
    return String.format("%02d:%02d:%02d", hours, minutes, remainingSeconds)
}
@SuppressLint("DefaultLocale")
fun Long.formatDuration(): String{
    val totalSeconds = this/1000
    val hours = totalSeconds/3600
    val minutes = (totalSeconds%3600)/60
    val seconds = totalSeconds%60
    return String.format("%02dh %02dm %02ds",hours, minutes, seconds)
}
