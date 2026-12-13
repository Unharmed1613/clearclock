package de.privat.uhr.alarm.schedule

interface AlarmScheduler {
    fun schedule(alarmId: Long, triggerAtMillis: Long)
    fun cancel(alarmId: Long)
}
