package com.aacroche.polenalert.domain

interface AlertScheduler {
    fun schedule()
    fun cancel()
    fun runNow()
}