package dev.eknath.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.currentCompositionLocalContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.uikit.LocalUIViewController
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView
import androidx.compose.ui.window.DialogProperties
import com.mohamedrejeb.calf.ui.dialog.AdaptiveAlertDialog
import com.mohamedrejeb.calf.ui.dialog.uikit.AlertDialogIosActionStyle
import com.mohamedrejeb.calf.ui.sheet.AdaptiveBottomSheet
import com.mohamedrejeb.calf.ui.sheet.rememberAdaptiveSheetState
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number
import platform.Foundation.NSCalendar
import platform.Foundation.NSCalendarIdentifierGregorian
import platform.Foundation.NSDateComponents
import platform.Foundation.NSLocale
import platform.Foundation.NSNotificationCenter
import platform.Foundation.currentLocale
import platform.UIKit.UIApplicationDidBecomeActiveNotification
import platform.UIKit.UIApplicationWillResignActiveNotification
import platform.UIKit.UIViewController
import platform.UIKit.NSDirectionalRectEdgeTrailing
import platform.UIKit.NSLineBreakByTruncatingTail
import platform.UIKit.UIAction
import platform.UIKit.UIButton
import platform.UIKit.UIButtonConfiguration
import platform.UIKit.UIButtonTypeSystem
import platform.UIKit.UICalendarSelectionSingleDate
import platform.UIKit.UICalendarSelectionSingleDateDelegateProtocol
import platform.UIKit.UICalendarView
import platform.UIKit.UIColor
import platform.UIKit.UIControlEventValueChanged
import platform.UIKit.UIImage
import platform.UIKit.UIMenu
import platform.UIKit.UIMenuElementState
import platform.UIKit.UISwitch
import platform.UIKit.UIUserInterfaceStyle
import platform.UIKit.UIView
import platform.UIKit.accessibilityLabel
import platform.UIKit.accessibilityValue
import platform.darwin.NSObject

internal actual val native: NativeControls? = SystemControls

/** As tall as the system's calendar with six weeks. */
private val CALENDAR_HEIGHT = 440.dp

/** The system's sheets that are up, the lowest first. Each says whether it is still wanted. */
private val sheetsUp = mutableListOf<() -> Boolean>()

/** About as long as the system takes to dismiss a sheet. */
private const val DISMISSAL = 450L

/** The controller at the top of what is presented over this one: the only one that can present. */
private fun UIViewController.top(): UIViewController = generateSequence(this) { it.presentedViewController }.last()

/** Something presented over this one is on its way in or out, and nothing can be presented until it is done. */
private fun UIViewController.busy(): Boolean = generateSequence(presentedViewController) { it.presentedViewController }.any { it.isBeingPresented() || it.isBeingDismissed() }

/**
 * Calf presents from [LocalUIViewController]. That one may be presenting a sheet already, and then an alert or a second
 * sheet would not appear. So this waits for what is leaving, and gives [content] the controller on top.
 */
@Composable
private fun FromTheTop(wanted: () -> Boolean = { true }, content: @Composable () -> Unit) {
    val here = LocalUIViewController.current
    var top by remember(here) { mutableStateOf<UIViewController?>(null) }
    LaunchedEffect(here) {
        // A frame first, so that a sheet closing at the same time has said so. One closed while it waits is not shown.
        do withFrameNanos { } while (!wanted() || sheetsUp.any { !it() } || here.busy())
        top = here.top()
    }
    top?.let { CompositionLocalProvider(LocalUIViewController provides it, content = content) }
}

/** False while another app, the list of open apps or a system question has the person's attention. */
@Composable
private fun appIsActive(): Boolean {
    var active by remember { mutableStateOf(true) }
    DisposableEffect(Unit) {
        val center = NSNotificationCenter.defaultCenter
        val away = center.addObserverForName(UIApplicationWillResignActiveNotification, null, null) { active = false }
        val back = center.addObserverForName(UIApplicationDidBecomeActiveNotification, null, null) { active = true }
        onDispose {
            center.removeObserver(away)
            center.removeObserver(back)
        }
    }
    return active
}

/** The one place that knows UIKit and Calf. */
private object SystemControls : NativeControls {
    // UIKit's own switch: the one in Calf 1.0.0 is drawn to look like it.
    @OptIn(ExperimentalForeignApi::class, ExperimentalComposeUiApi::class)
    @Composable
    override fun Switch(on: Boolean, onChange: (Boolean) -> Unit) {
        val change by rememberUpdatedState(onChange)
        var flips by remember { mutableIntStateOf(0) }
        val switch = remember {
            UISwitch().apply {
                setOn(on, animated = false)
                addAction(
                    UIAction.actionWithHandler { action ->
                        change((action?.sender as UISwitch).on)
                        flips++
                    },
                    forControlEvents = UIControlEventValueChanged,
                )
            }
        }
        // The knob has already moved when the caller hears of it. This also moves it back if the caller does not take the change.
        LaunchedEffect(on, flips) { switch.setOn(on, animated = true) }
        val (width, height) = remember { switch.intrinsicContentSize.useContents { width.dp to height.dp } }
        val tint = LocalKit.current.accent.toUIColor()
        UIKitView(
            factory = { switch },
            modifier = Modifier.size(width, height),
            update = { it.onTintColor = tint },
            // Above the canvas: below it, the corners around the switch would not have the colour of what it lies on.
            properties = UIKitInteropProperties(placedAsOverlay = true),
        )
    }

    @Composable
    override fun Alert(title: String, text: String, confirm: String, dismiss: String, onConfirm: () -> Unit, onClose: () -> Unit) {
        val yes by rememberUpdatedState(onConfirm)
        val no by rememberUpdatedState(onClose)
        // Calf calls "dismiss" once more when it takes the alert away, so only the first answer counts, and none after that.
        var answered by remember { mutableStateOf(false) }
        fun answer(call: () -> Unit) {
            if (!answered) {
                answered = true
                call()
            }
        }
        FromTheTop {
            AdaptiveAlertDialog(
                onConfirm = { answer(yes) },
                onDismiss = { answer(no) },
                confirmText = confirm,
                dismissText = dismiss,
                title = title,
                text = text,
                iosConfirmButtonStyle = AlertDialogIosActionStyle.Destructive,
                iosDismissButtonStyle = AlertDialogIosActionStyle.Cancel,
                properties = DialogProperties(dismissOnClickOutside = false), // as the system's own alerts
            )
        }
        DisposableEffect(Unit) { onDispose { answered = true } }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Sheet(open: Boolean, onClose: () -> Unit, mayClose: () -> Boolean, content: @Composable ColumnScope.() -> Unit) {
        val isOpen by rememberUpdatedState(open)
        val may by rememberUpdatedState(mayClose)
        val close by rememberUpdatedState(onClose)
        val inside by rememberUpdatedState(content)
        val outer by rememberUpdatedState(currentCompositionLocalContext)
        val kit = LocalKit.current
        // A sheet that went away while the caller still wants it is shown again, as a new one.
        var turn by remember { mutableIntStateOf(0) }
        var went by remember { mutableStateOf(false) }
        LaunchedEffect(went) {
            if (went) {
                repeat(2) { withFrameNanos { } } // the caller has had its say by then
                if (isOpen) turn++
                went = false
            }
        }
        key(turn) {
            val answers = remember { SheetAnswers({ isOpen }, { may() }, { close() }) }
            // One lambda for the life of the sheet: a new one could give a new state.
            val mayChange = remember { { value: SheetValue -> value != SheetValue.Hidden || answers.mayGo() } }
            val sheet = rememberAdaptiveSheetState(skipPartiallyExpanded = true, confirmValueChange = mayChange)
            val last by rememberUpdatedState(sheet)
            var hidden by remember { mutableStateOf(false) }
            val wanted = remember { { isOpen } }
            LaunchedEffect(open) {
                if (!open) {
                    hidden = true
                    // Under a sheet that closes at the same time, wait for that one: UIKit takes the top one first.
                    val above = sheetsUp.drop(sheetsUp.indexOf(wanted) + 1)
                    if (above.isNotEmpty() && above.none { it() }) delay(DISMISSAL)
                    sheet.hide()
                } else if (hidden) {
                    hidden = false
                    sheet.show()
                }
            }
            // Also when the whole screen goes, and the sheet with it.
            DisposableEffect(answers) {
                sheetsUp.add(wanted)
                onDispose {
                    sheetsUp.remove(wanted)
                    answers.leaving = true
                    MainScope().launch { last.hide() }
                }
            }
            FromTheTop(wanted) {
                AdaptiveBottomSheet(
                    onDismissRequest = {
                        answers.gone()
                        went = true
                    },
                    adaptiveSheetState = sheet,
                    containerColor = kit.raised,
                    contentColor = kit.ink,
                ) {
                    // The sheet may be a view controller of its own. What the app provides (its theme) is given to it again,
                    // with what the sheet itself provides (focus, keyboard, where UIKit views go) on top.
                    val own = currentCompositionLocalContext
                    CompositionLocalProvider(outer) {
                        CompositionLocalProvider(own) {
                            // It lies above whatever the app draws to hide itself in the list of open apps, so it hides too.
                            val shown = if (appIsActive()) 1f else 0f
                            Column(
                                Modifier.fillMaxWidth().background(kit.raised).alpha(shown).imePadding().padding(20.dp),
                                content = inside,
                            )
                        }
                    }
                }
            }
        }
    }

    // UIKit's own calendar: it takes a day as year, month and day of the month, with no time of day or time zone.
    @OptIn(ExperimentalForeignApi::class, ExperimentalComposeUiApi::class)
    @Composable
    override fun Calendar(chosen: LocalDate?, today: LocalDate, onPick: (LocalDate) -> Unit, modifier: Modifier) {
        val kit = LocalKit.current
        val pick by rememberUpdatedState(onPick)
        val day by rememberUpdatedState(chosen)
        // LocalDate counts in the Gregorian calendar, whatever the device is set to.
        val calendar = remember { NSCalendar(calendarIdentifier = NSCalendarIdentifierGregorian).also { it.locale = NSLocale.currentLocale } }
        val picked = remember { DayPicked(calendar, { day }, { pick(it) }) } // the selection holds it only weakly
        val selection = remember { UICalendarSelectionSingleDate(delegate = picked) }
        val view = remember {
            UICalendarView().also {
                it.calendar = calendar
                it.selectionBehavior = selection
                it.visibleDateComponents = (chosen ?: today).components(calendar)
            }
        }
        LaunchedEffect(chosen) {
            selection.setSelectedDate(chosen?.components(calendar), animated = false)
            if (chosen != null) view.setVisibleDateComponents(chosen.components(calendar), animated = false)
        }
        UIKitView(
            factory = { view },
            modifier = modifier.fillMaxWidth().height(CALENDAR_HEIGHT),
            update = { it.follow(kit) },
            properties = UIKitInteropProperties(placedAsOverlay = true, isNativeAccessibilityEnabled = true),
        )
    }

    // UIKit's own menu: an item of Calf 1.0.0 can't be marked as the chosen one.
    @OptIn(ExperimentalForeignApi::class, ExperimentalComposeUiApi::class)
    @Composable
    override fun Menu(title: String, names: List<String>, chosen: Int, onChoose: (Int) -> Unit, modifier: Modifier) {
        val kit = LocalKit.current
        val choose by rememberUpdatedState(onChoose)
        val textSize = LocalDensity.current.fontScale
        val button = remember { UIButton.buttonWithType(UIButtonTypeSystem).also { it.showsMenuAsPrimaryAction = true } }
        val (width, height) = remember(title, names, chosen, textSize) {
            val name = names.getOrNull(chosen)
            button.configuration = UIButtonConfiguration.grayButtonConfiguration().also {
                it.title = name ?: title
                it.image = UIImage.systemImageNamed("chevron.up.chevron.down")
                it.imagePlacement = NSDirectionalRectEdgeTrailing
                it.imagePadding = 8.0
                it.titleLineBreakMode = NSLineBreakByTruncatingTail
            }
            button.menu = UIMenu.menuWithChildren(
                names.mapIndexed { index, option ->
                    UIAction.actionWithTitle(option, image = null, identifier = null) { choose(index) }
                        .also { it.state = if (index == chosen) UIMenuElementState.UIMenuElementStateOn else UIMenuElementState.UIMenuElementStateOff }
                },
            )
            button.accessibilityLabel = title
            button.accessibilityValue = name
            button.intrinsicContentSize.useContents { width.dp to height.dp }
        }
        UIKitView(
            factory = { button },
            modifier = modifier.size(width, max(height, 44.dp)),
            update = { it.follow(kit) },
            properties = UIKitInteropProperties(placedAsOverlay = true, isNativeAccessibilityEnabled = true),
        )
    }
}

/** Hears which day was pressed in the system's calendar. */
internal class DayPicked(
    private val calendar: NSCalendar,
    private val chosen: () -> LocalDate?,
    private val onPick: (LocalDate) -> Unit,
) : NSObject(), UICalendarSelectionSingleDateDelegateProtocol {
    override fun dateSelection(selection: UICalendarSelectionSingleDate, didSelectDate: NSDateComponents?) {
        val day = if (didSelectDate != null) {
            LocalDate(didSelectDate.year.toInt(), didSelectDate.month.toInt(), didSelectDate.day.toInt())
        } else {
            // The chosen day was pressed again, which the system takes as "none". It stays chosen, and is picked again.
            chosen()?.also { selection.setSelectedDate(it.components(calendar), animated = false) } ?: return
        }
        onPick(day)
    }
}

/** A day for UIKit, with no time of day or time zone. */
internal fun LocalDate.components(calendar: NSCalendar): NSDateComponents = NSDateComponents().also {
    it.calendar = calendar
    it.year = year.toLong()
    it.month = month.number.toLong()
    it.day = day.toLong()
}

/** Makes a view follow the kit's light or dark and its accent, which can differ from the window's. */
private fun UIView.follow(kit: KitStyle) {
    overrideUserInterfaceStyle = if (kit.raised.luminance() < 0.5f) UIUserInterfaceStyle.UIUserInterfaceStyleDark else UIUserInterfaceStyle.UIUserInterfaceStyleLight
    tintColor = kit.accent.toUIColor()
}

private fun Color.toUIColor() = UIColor.colorWithRed(red.toDouble(), green.toDouble(), blue.toDouble(), alpha.toDouble())
