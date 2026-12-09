package com.earnreels.app.features.focus

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.os.SystemClock
import com.earnreels.app.data.local.EarnReelsDatabase
import com.earnreels.app.data.preferences.UserPreferences
import com.earnreels.app.data.repository.FocusRepository
import com.earnreels.app.data.repository.RewardsRepository
import com.earnreels.app.data.repository.StreakRepository
import com.earnreels.app.data.repository.StudyGoalRepository
import com.earnreels.app.domain.model.SessionMode
import com.earnreels.app.domain.usecase.CompleteFocusSessionUseCase
import com.earnreels.app.notifications.FocusNotificationHelper
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class TimerStatus {
    IDLE,
    RUNNING,
    PAUSED,
    COMPLETED
}

data class FocusCompletionSummary(
    val mode: SessionMode,
    val elapsedMinutes: Int,
    val earnedMinutes: Int
)

class FocusTimerService : Service() {

    private val exceptionHandler = CoroutineExceptionHandler { _, _ ->
        _statusFlow.value = TimerStatus.IDLE
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }
    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob() + exceptionHandler)
    private var timerJob: Job? = null

    private val controller = FocusTimerController { SystemClock.elapsedRealtime() }
    private var durationMinutes = 25
    private var sessionId: Long = 0
    private var startDate: String? = null
    private var linkedGoalId: Long = 0
    private var linkedGoalTitle: String? = null

    override fun onCreate() {
        super.onCreate()
        FocusNotificationHelper.createNotificationChannel(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                if (controller.status == TimerStatus.RUNNING || controller.status == TimerStatus.PAUSED) {
                    return START_NOT_STICKY
                }
                durationMinutes = intent.getIntExtra(EXTRA_DURATION_MINUTES, 25)
                sessionId = intent.getLongExtra(EXTRA_SESSION_ID, 0)
                startDate = intent.getStringExtra(EXTRA_START_DATE)
                linkedGoalId = intent.getLongExtra(EXTRA_LINKED_GOAL_ID, 0)
                linkedGoalTitle = intent.getStringExtra(EXTRA_LINKED_GOAL_TITLE)

                controller.start(durationMinutes)
                startCountdown()
            }
            ACTION_START_STOPWATCH -> {
                if (controller.status == TimerStatus.RUNNING || controller.status == TimerStatus.PAUSED) {
                    return START_NOT_STICKY
                }
                sessionId = intent.getLongExtra(EXTRA_SESSION_ID, 0)
                startDate = intent.getStringExtra(EXTRA_START_DATE)
                linkedGoalId = intent.getLongExtra(EXTRA_LINKED_GOAL_ID, 0)
                linkedGoalTitle = intent.getStringExtra(EXTRA_LINKED_GOAL_TITLE)
                val startElapsed = intent.getLongExtra(EXTRA_START_ELAPSED_REALTIME, SystemClock.elapsedRealtime())
                val startWall = intent.getLongExtra(EXTRA_START_WALL_CLOCK, System.currentTimeMillis())

                controller.startCountUp(startElapsed, startWall)
                startStopwatchLoop()
            }
            ACTION_STOP_AND_FINISH -> stopAndFinishStopwatch()
            ACTION_PAUSE -> pauseCountdown()
            ACTION_RESUME -> resumeCountdown()
            ACTION_CANCEL -> cancelCountdown()
        }
        return START_NOT_STICKY
    }

    private fun startCountdown() {
        timerJob?.cancel()
        _activeModeFlow.value = SessionMode.COUNTDOWN
        _lastCompletionSummaryFlow.value = null
        _statusFlow.value = controller.status
        _remainingSecondsFlow.value = controller.remainingSeconds
        _totalSecondsFlow.value = controller.totalSeconds
        _activeGoalTitleFlow.value = linkedGoalTitle

        val notification = FocusNotificationHelper.buildNotification(
            this, controller.remainingSeconds, controller.totalSeconds, isPaused = false
        )
        startForeground(FocusNotificationHelper.NOTIFICATION_ID, notification)
        serviceScope.launch(Dispatchers.IO) {
            UserPreferences(applicationContext).saveActiveFocusSession(
                ActiveFocusSessionState(
                    sessionId = sessionId,
                    mode = SessionMode.COUNTDOWN,
                    startDate = startDate ?: java.time.LocalDate.now().toString(),
                    startElapsedRealtime = controller.startElapsedRealtime,
                    startWallClockMillis = System.currentTimeMillis(),
                    durationMinutes = durationMinutes,
                    linkedGoalId = linkedGoalId.takeIf { it > 0L },
                    linkedGoalTitle = linkedGoalTitle
                )
            )
        }
        runCountdownLoop()
    }

    private fun startStopwatchLoop() {
        timerJob?.cancel()
        _activeModeFlow.value = SessionMode.COUNT_UP
        _lastCompletionSummaryFlow.value = null
        _statusFlow.value = controller.status
        _elapsedSecondsFlow.value = controller.elapsedSeconds
        _activeGoalTitleFlow.value = linkedGoalTitle

        val notification = FocusNotificationHelper.buildStopwatchNotification(
            this,
            controller.startWallClockMillis
        )
        startForeground(FocusNotificationHelper.NOTIFICATION_ID, notification)

        serviceScope.launch(Dispatchers.IO) {
            UserPreferences(applicationContext).saveActiveFocusSession(
                ActiveFocusSessionState(
                    sessionId = sessionId,
                    mode = SessionMode.COUNT_UP,
                    startDate = startDate ?: java.time.LocalDate.now().toString(),
                    startElapsedRealtime = controller.startElapsedRealtime,
                    startWallClockMillis = controller.startWallClockMillis,
                    durationMinutes = 0,
                    linkedGoalId = linkedGoalId.takeIf { it > 0L },
                    linkedGoalTitle = linkedGoalTitle
                )
            )
        }

        timerJob = serviceScope.launch {
            while (controller.status == TimerStatus.RUNNING) {
                val elapsed = controller.tick()
                _elapsedSecondsFlow.value = elapsed
                if (controller.hasReachedStopwatchCap()) {
                    stopAndFinishStopwatch(autoFinished = true)
                    break
                }
                delay(1000L)
            }
        }
    }

    private fun stopAndFinishStopwatch(autoFinished: Boolean = false) {
        if (controller.mode != SessionMode.COUNT_UP || controller.status != TimerStatus.RUNNING) return
        timerJob?.cancel()
        val finalElapsedSeconds = controller.tick()
        val elapsedMinutes = (finalElapsedSeconds / 60).coerceIn(0, com.earnreels.app.domain.model.FocusSession.MAX_DURATION_MINUTES)
        serviceScope.launch {
            controller.finishAndStop(
                persistCompletion = { completeStopwatchSafely(elapsedMinutes, autoFinished) },
                onStopService = {
                    _statusFlow.value = controller.status
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
            )
        }
    }

    private fun pauseCountdown() {
        if (!controller.pause()) return
        timerJob?.cancel()
        _remainingSecondsFlow.value = controller.remainingSeconds
        _statusFlow.value = controller.status
        val notification = FocusNotificationHelper.buildNotification(
            this, controller.remainingSeconds, controller.totalSeconds, isPaused = true
        )
        updateNotification(notification)
    }

    private fun resumeCountdown() {
        if (!controller.resume()) return
        timerJob?.cancel()
        _statusFlow.value = controller.status
        val notification = FocusNotificationHelper.buildNotification(
            this, controller.remainingSeconds, controller.totalSeconds, isPaused = false
        )
        updateNotification(notification)
        runCountdownLoop()
    }

    private fun runCountdownLoop() {
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        timerJob = serviceScope.launch {
            while (controller.remainingSeconds > 0) {
                delay(1000L)
                val remaining = controller.tick()
                _remainingSecondsFlow.value = remaining

                val updatedNotification = FocusNotificationHelper.buildNotification(
                    this@FocusTimerService, remaining, controller.totalSeconds, isPaused = false
                )
                notificationManager.notify(FocusNotificationHelper.NOTIFICATION_ID, updatedNotification)
            }

            // Persist reward BEFORE stopping the service so onDestroy() cannot cancel the DB write.
            controller.finishAndStop(
                persistCompletion = { completeSessionSafely() },
                onStopService = {
                    _statusFlow.value = controller.status
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
            )
        }
    }

    private fun updateNotification(notification: android.app.Notification) {
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(FocusNotificationHelper.NOTIFICATION_ID, notification)
    }

    private fun cancelCountdown() {
        timerJob?.cancel()
        controller.cancel()
        _statusFlow.value = controller.status
        _remainingSecondsFlow.value = controller.remainingSeconds
        _elapsedSecondsFlow.value = 0
        _activeGoalTitleFlow.value = null
        serviceScope.launch(Dispatchers.IO) {
            UserPreferences(applicationContext).clearActiveFocusSession()
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private suspend fun completeSessionSafely() {
        val awarded = withContext(Dispatchers.IO) {
            val db = EarnReelsDatabase.getInstance(applicationContext)
            val prefs = UserPreferences(applicationContext)
            val focusRepo = FocusRepository(db.focusSessionDao())
            val rewardsRepo = RewardsRepository(db.reelsAllowanceDao(), db.rewardTransactionDao(), prefs)
            val streakRepo = StreakRepository(db.streakDao(), rewardsRepo)
            val goalRepo = StudyGoalRepository(db.studyGoalDao())
            val completeUseCase = CompleteFocusSessionUseCase(focusRepo, rewardsRepo, streakRepo, goalRepo)

            val result = completeUseCase(sessionId, durationMinutes, if (linkedGoalId > 0) linkedGoalId else null)
            prefs.clearActiveFocusSession()
            result
        }
        _lastCompletionSummaryFlow.value = FocusCompletionSummary(
            mode = SessionMode.COUNTDOWN,
            elapsedMinutes = durationMinutes,
            earnedMinutes = awarded
        )
        _activeGoalTitleFlow.value = null
    }

    private suspend fun completeStopwatchSafely(elapsedMinutes: Int, autoFinished: Boolean = false) {
        val awarded = withContext(Dispatchers.IO) {
            val db = EarnReelsDatabase.getInstance(applicationContext)
            val prefs = UserPreferences(applicationContext)
            val focusRepo = FocusRepository(db.focusSessionDao())
            val rewardsRepo = RewardsRepository(db.reelsAllowanceDao(), db.rewardTransactionDao(), prefs)
            val streakRepo = StreakRepository(db.streakDao(), rewardsRepo)
            val goalRepo = StudyGoalRepository(db.studyGoalDao())

            val amount = com.earnreels.app.domain.usecase.CalculateRewardUseCase().forFocusSession(elapsedMinutes)
            val rewarded = if (amount > 0 && !focusRepo.isSessionCompleted(sessionId)) {
                rewardsRepo.awardReward(
                    date = startDate ?: java.time.LocalDate.now().toString(),
                    habitType = com.earnreels.app.domain.model.HabitRewardType.fromFocusDuration(elapsedMinutes),
                    rewardMinutes = amount,
                    description = "Stopwatch focus (${elapsedMinutes}m)",
                    allowMultipleSameDay = true
                )
            } else 0
            focusRepo.completeSession(sessionId, rewarded, actualDurationMinutes = elapsedMinutes)
            if (rewarded > 0) {
                streakRepo.recordHabitCompletion(StreakRepository.FOCUS, startDate ?: java.time.LocalDate.now().toString())
            }
            if (linkedGoalId > 0 && elapsedMinutes > 0) {
                goalRepo.logProgress(linkedGoalId, elapsedMinutes)
            }
            prefs.clearActiveFocusSession()
            rewarded
        }
        if (autoFinished) {
            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.notify(
                FocusNotificationHelper.COMPLETION_NOTIFICATION_ID,
                FocusNotificationHelper.buildStopwatchAutoFinishNotification(this, elapsedMinutes, awarded)
            )
        }
        _lastCompletionSummaryFlow.value = FocusCompletionSummary(
            mode = SessionMode.COUNT_UP,
            elapsedMinutes = elapsedMinutes,
            earnedMinutes = awarded
        )
        _activeGoalTitleFlow.value = null
    }

    override fun onDestroy() {
        super.onDestroy()
        timerJob?.cancel()
        controller.onServiceDestroyed()
        _statusFlow.value = controller.status
        serviceScope.cancel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "com.earnreels.app.action.START_FOCUS"
        const val ACTION_START_STOPWATCH = "com.earnreels.app.action.START_STOPWATCH"
        const val ACTION_STOP_AND_FINISH = "com.earnreels.app.action.STOP_AND_FINISH"
        const val ACTION_PAUSE = "com.earnreels.app.action.PAUSE_FOCUS"
        const val ACTION_RESUME = "com.earnreels.app.action.RESUME_FOCUS"
        const val ACTION_CANCEL = "com.earnreels.app.action.CANCEL_FOCUS"

        const val EXTRA_DURATION_MINUTES = "extra_duration_minutes"
        const val EXTRA_SESSION_ID = "extra_session_id"
        const val EXTRA_START_DATE = "extra_start_date"
        const val EXTRA_START_ELAPSED_REALTIME = "extra_start_elapsed_realtime"
        const val EXTRA_START_WALL_CLOCK = "extra_start_wall_clock"
        const val EXTRA_LINKED_GOAL_ID = "extra_linked_goal_id"
        const val EXTRA_LINKED_GOAL_TITLE = "extra_linked_goal_title"

        private val _statusFlow = MutableStateFlow(TimerStatus.IDLE)
        val statusFlow: StateFlow<TimerStatus> = _statusFlow.asStateFlow()

        private val _activeModeFlow = MutableStateFlow(SessionMode.COUNTDOWN)
        val activeModeFlow: StateFlow<SessionMode> = _activeModeFlow.asStateFlow()

        private val _remainingSecondsFlow = MutableStateFlow(25 * 60)
        val remainingSecondsFlow: StateFlow<Int> = _remainingSecondsFlow.asStateFlow()

        private val _totalSecondsFlow = MutableStateFlow(25 * 60)
        val totalSecondsFlow: StateFlow<Int> = _totalSecondsFlow.asStateFlow()

        private val _elapsedSecondsFlow = MutableStateFlow(0)
        val elapsedSecondsFlow: StateFlow<Int> = _elapsedSecondsFlow.asStateFlow()

        private val _activeGoalTitleFlow = MutableStateFlow<String?>(null)
        val activeGoalTitleFlow: StateFlow<String?> = _activeGoalTitleFlow.asStateFlow()

        private val _lastCompletionSummaryFlow = MutableStateFlow<FocusCompletionSummary?>(null)
        val lastCompletionSummaryFlow: StateFlow<FocusCompletionSummary?> = _lastCompletionSummaryFlow.asStateFlow()

        fun acknowledgeCompletion() {
            _lastCompletionSummaryFlow.value = null
            if (_statusFlow.value == TimerStatus.COMPLETED) {
                _statusFlow.value = TimerStatus.IDLE
            }
        }

        fun start(
            context: Context,
            durationMinutes: Int,
            sessionId: Long,
            linkedGoalId: Long? = null,
            linkedGoalTitle: String? = null
        ) {
            val intent = Intent(context, FocusTimerService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_DURATION_MINUTES, durationMinutes)
                putExtra(EXTRA_SESSION_ID, sessionId)
                if (linkedGoalId != null) putExtra(EXTRA_LINKED_GOAL_ID, linkedGoalId)
                if (linkedGoalTitle != null) putExtra(EXTRA_LINKED_GOAL_TITLE, linkedGoalTitle)
            }
            context.startForegroundService(intent)
        }

        fun startStopwatch(
            context: Context,
            sessionId: Long,
            startDate: String,
            startElapsedRealtime: Long = SystemClock.elapsedRealtime(),
            startWallClockMillis: Long = System.currentTimeMillis(),
            linkedGoalId: Long? = null,
            linkedGoalTitle: String? = null
        ) {
            val intent = Intent(context, FocusTimerService::class.java).apply {
                action = ACTION_START_STOPWATCH
                putExtra(EXTRA_SESSION_ID, sessionId)
                putExtra(EXTRA_START_DATE, startDate)
                putExtra(EXTRA_START_ELAPSED_REALTIME, startElapsedRealtime)
                putExtra(EXTRA_START_WALL_CLOCK, startWallClockMillis)
                if (linkedGoalId != null) putExtra(EXTRA_LINKED_GOAL_ID, linkedGoalId)
                if (linkedGoalTitle != null) putExtra(EXTRA_LINKED_GOAL_TITLE, linkedGoalTitle)
            }
            context.startForegroundService(intent)
        }

        fun stopAndFinish(context: Context) {
            val intent = Intent(context, FocusTimerService::class.java).apply {
                action = ACTION_STOP_AND_FINISH
            }
            context.startService(intent)
        }

        fun pause(context: Context) {
            val intent = Intent(context, FocusTimerService::class.java).apply {
                action = ACTION_PAUSE
            }
            context.startService(intent)
        }

        fun resume(context: Context) {
            val intent = Intent(context, FocusTimerService::class.java).apply {
                action = ACTION_RESUME
            }
            context.startService(intent)
        }

        fun cancel(context: Context) {
            val intent = Intent(context, FocusTimerService::class.java).apply {
                action = ACTION_CANCEL
            }
            context.startService(intent)
        }
    }
}
