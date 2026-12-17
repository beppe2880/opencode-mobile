package io.github.beppe2880.opencodemobile.runtime

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Shows the runtime state with Start and Stop; the service never starts without the user. */
class RuntimeActivity : Activity() {

    private val controller by lazy { runtimeController }
    private val scope: CoroutineScope = MainScope()
    private var observer: Job? = null
    private lateinit var state: TextView
    private lateinit var start: Button
    private lateinit var stop: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val padding = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 24f, resources.displayMetrics).toInt()
        state = TextView(this).apply {
            id = R.id.runtime_state
            setTextAppearance(android.R.style.TextAppearance_Material_Title)
        }
        start = Button(this).apply {
            id = R.id.runtime_start
            setText(R.string.runtime_start)
            setOnClickListener { onStartClicked() }
        }
        stop = Button(this).apply {
            id = R.id.runtime_stop
            setText(R.string.runtime_stop)
            setOnClickListener { controller.stop() }
        }
        val intro = TextView(this).apply { setText(R.string.runtime_intro) }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            listOf(intro, state, start, stop).forEach { view ->
                addView(
                    view,
                    LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        topMargin = padding / 2
                    },
                )
            }
            ViewCompat.setOnApplyWindowInsetsListener(this) { view, insets ->
                val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
                view.setPadding(padding + bars.left, padding + bars.top, padding + bars.right, padding + bars.bottom)
                insets
            }
        }
        setContentView(content)
    }

    override fun onStart() {
        super.onStart()
        observer = scope.launch { controller.status.collect(::render) }
    }

    override fun onStop() {
        observer?.cancel()
        observer = null
        super.onStop()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun render(status: RuntimeStatus) {
        state.text = statusText(this, status)
        start.isEnabled = status == RuntimeStatus.Stopped || status == RuntimeStatus.Error
        stop.isEnabled = status == RuntimeStatus.Starting || status is RuntimeStatus.Running
    }

    private fun onStartClicked() {
        // The Stop action lives in the notification: ask once, the service runs either way.
        val permission = Manifest.permission.POST_NOTIFICATIONS
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(permission), 0)
        }
        startForegroundService(RuntimeService.startIntent(this))
    }
}
