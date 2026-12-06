package com.example.myapplication.player

import android.media.AudioDeviceInfo
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioOutputsDisconnectTest {

    private val speaker = AudioOutputs.DeviceSnapshot(id = 1, type = AudioDeviceInfo.TYPE_BUILTIN_SPEAKER)
    private val earpiece = AudioOutputs.DeviceSnapshot(id = 2, type = AudioDeviceInfo.TYPE_BUILTIN_EARPIECE)
    private val wiredHeadphones = AudioOutputs.DeviceSnapshot(id = 10, type = AudioDeviceInfo.TYPE_WIRED_HEADPHONES)
    private val wiredHeadset = AudioOutputs.DeviceSnapshot(id = 11, type = AudioDeviceInfo.TYPE_WIRED_HEADSET)
    private val wiredMic = AudioOutputs.DeviceSnapshot(id = 12, type = AudioDeviceInfo.TYPE_WIRED_HEADSET, isSink = false)
    private val usbHeadset = AudioOutputs.DeviceSnapshot(id = 20, type = AudioDeviceInfo.TYPE_USB_HEADSET)
    private val usbDac = AudioOutputs.DeviceSnapshot(id = 21, type = AudioDeviceInfo.TYPE_USB_DEVICE)
    private val analogDock = AudioOutputs.DeviceSnapshot(id = 22, type = AudioDeviceInfo.TYPE_DOCK_ANALOG)
    private val btA2dp = AudioOutputs.DeviceSnapshot(id = 30, type = AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)
    private val btSco = AudioOutputs.DeviceSnapshot(id = 31, type = AudioDeviceInfo.TYPE_BLUETOOTH_SCO)
    private val bleLeft = AudioOutputs.DeviceSnapshot(id = 40, type = AudioDeviceInfo.TYPE_BLE_HEADSET)
    private val bleRight = AudioOutputs.DeviceSnapshot(id = 41, type = AudioDeviceInfo.TYPE_BLE_HEADSET)
    private val bleSpeaker = AudioOutputs.DeviceSnapshot(id = 42, type = AudioDeviceInfo.TYPE_BLE_SPEAKER)
    private val hearingAid = AudioOutputs.DeviceSnapshot(id = 50, type = AudioDeviceInfo.TYPE_HEARING_AID)
    private val hdmi = AudioOutputs.DeviceSnapshot(id = 60, type = AudioDeviceInfo.TYPE_HDMI)
    private val remoteSubmix = AudioOutputs.DeviceSnapshot(id = 70, type = AudioDeviceInfo.TYPE_REMOTE_SUBMIX)

    @Test
    fun wiredHeadphonesAndHeadsetDisconnectWhilePlayingPauses() {
        val headphonesDecision = AudioOutputs.evaluateDeviceRemoval(
            removed = listOf(wiredHeadphones),
            remaining = listOf(speaker, earpiece),
            preferredDeviceId = null,
            isCasting = false,
            wantsToPlay = true
        )
        assertTrue(headphonesDecision.shouldPause)
        assertFalse(headphonesDecision.clearPreferredDevice)

        val headsetDecision = AudioOutputs.evaluateDeviceRemoval(
            removed = listOf(wiredHeadset, wiredMic),
            remaining = listOf(speaker, earpiece),
            preferredDeviceId = null,
            isCasting = false,
            wantsToPlay = true
        )
        assertTrue(headsetDecision.shouldPause)
        assertFalse(headsetDecision.clearPreferredDevice)
    }

    @Test
    fun usbHeadsetDacAndDockDisconnectWhilePlayingPauses() {
        for (device in listOf(usbHeadset, usbDac, analogDock)) {
            val decision = AudioOutputs.evaluateDeviceRemoval(
                removed = listOf(device),
                remaining = listOf(speaker, earpiece),
                preferredDeviceId = null,
                isCasting = false,
                wantsToPlay = true
            )
            assertTrue("Expected pause for device type ${device.type}", decision.shouldPause)
        }
    }

    @Test
    fun bluetoothA2dpDisconnectPausesEvenWhenScoLingers() {
        val decision = AudioOutputs.evaluateDeviceRemoval(
            removed = listOf(btA2dp),
            remaining = listOf(speaker, earpiece, btSco),
            preferredDeviceId = null,
            isCasting = false,
            wantsToPlay = true
        )
        assertTrue(decision.shouldPause)
        assertFalse(decision.clearPreferredDevice)
    }

    @Test
    fun bluetoothLeAudioDualEndpointWaitsUntilLastEndpointDisconnects() {
        // First BLE endpoint drops while the second BLE endpoint is still active -> keep playing.
        val firstDrop = AudioOutputs.evaluateDeviceRemoval(
            removed = listOf(bleLeft),
            remaining = listOf(speaker, bleRight),
            preferredDeviceId = null,
            isCasting = false,
            wantsToPlay = true
        )
        assertFalse(firstDrop.shouldPause)

        // Last BLE endpoint drops -> only built-in speaker remains -> pause immediately.
        val lastDrop = AudioOutputs.evaluateDeviceRemoval(
            removed = listOf(bleRight),
            remaining = listOf(speaker),
            preferredDeviceId = null,
            isCasting = false,
            wantsToPlay = true
        )
        assertTrue(lastDrop.shouldPause)

        // Single BLE speaker disconnect -> pause immediately.
        val bleSpeakerDrop = AudioOutputs.evaluateDeviceRemoval(
            removed = listOf(bleSpeaker),
            remaining = listOf(speaker),
            preferredDeviceId = null,
            isCasting = false,
            wantsToPlay = true
        )
        assertTrue(bleSpeakerDrop.shouldPause)
    }

    @Test
    fun hearingAidAndHdmiDisconnectWhilePlayingPauses() {
        val hearingAidDecision = AudioOutputs.evaluateDeviceRemoval(
            removed = listOf(hearingAid),
            remaining = listOf(speaker),
            preferredDeviceId = null,
            isCasting = false,
            wantsToPlay = true
        )
        assertTrue(hearingAidDecision.shouldPause)

        val hdmiDecision = AudioOutputs.evaluateDeviceRemoval(
            removed = listOf(hdmi),
            remaining = listOf(speaker),
            preferredDeviceId = null,
            isCasting = false,
            wantsToPlay = true
        )
        assertTrue(hdmiDecision.shouldPause)
    }

    @Test
    fun switchingOrDisconnectingOnePairWhileAnotherHeadsetRemainsDoesNotFalsePause() {
        // Wired headphones still plugged in when Bluetooth disconnects -> audio stays private, no pause.
        val btGoneWiredRemains = AudioOutputs.evaluateDeviceRemoval(
            removed = listOf(btA2dp),
            remaining = listOf(speaker, wiredHeadphones),
            preferredDeviceId = btA2dp.id,
            isCasting = false,
            wantsToPlay = true
        )
        assertFalse(btGoneWiredRemains.shouldPause)
        assertTrue(btGoneWiredRemains.clearPreferredDevice)

        // Bluetooth still connected when wired headphones unplug -> no pause.
        val wiredGoneBtRemains = AudioOutputs.evaluateDeviceRemoval(
            removed = listOf(wiredHeadphones),
            remaining = listOf(speaker, btA2dp),
            preferredDeviceId = null,
            isCasting = false,
            wantsToPlay = true
        )
        assertFalse(wiredGoneBtRemains.shouldPause)
        assertFalse(wiredGoneBtRemains.clearPreferredDevice)
    }

    @Test
    fun nonMediaAndInputOnlyRemovalsNeverPause() {
        // Input-only microphone removal (isSink = false).
        val micOnly = AudioOutputs.evaluateDeviceRemoval(
            removed = listOf(wiredMic),
            remaining = listOf(speaker),
            preferredDeviceId = null,
            isCasting = false,
            wantsToPlay = true
        )
        assertFalse(micOnly.shouldPause)

        // Bluetooth SCO teardown (end of voice call) or screen recorder submix removal.
        val scoAndSubmix = AudioOutputs.evaluateDeviceRemoval(
            removed = listOf(btSco, remoteSubmix),
            remaining = listOf(speaker),
            preferredDeviceId = null,
            isCasting = false,
            wantsToPlay = true
        )
        assertFalse(scoAndSubmix.shouldPause)
    }

    @Test
    fun disconnectingHeadphonesWhileCastingNeverPauses() {
        val decision = AudioOutputs.evaluateDeviceRemoval(
            removed = listOf(btA2dp),
            remaining = listOf(speaker),
            preferredDeviceId = btA2dp.id,
            isCasting = true,
            wantsToPlay = true
        )
        assertFalse(decision.shouldPause)
        assertTrue(decision.clearPreferredDevice)
    }

    @Test
    fun disconnectingHeadphonesWhilePausedDoesNotPauseAgainButClearsStalePreferred() {
        val decision = AudioOutputs.evaluateDeviceRemoval(
            removed = listOf(btA2dp),
            remaining = listOf(speaker),
            preferredDeviceId = btA2dp.id,
            isCasting = false,
            wantsToPlay = false
        )
        assertFalse(decision.shouldPause)
        assertTrue(decision.clearPreferredDevice)
    }

    @Test
    fun explicitBuiltinSpeakerPinDoesNotPauseWhenUnusedHeadphonesDisconnect() {
        val decision = AudioOutputs.evaluateDeviceRemoval(
            removed = listOf(btA2dp),
            remaining = listOf(speaker, earpiece),
            preferredDeviceId = speaker.id,
            isCasting = false,
            wantsToPlay = true
        )
        assertFalse(decision.shouldPause)
        assertFalse(decision.clearPreferredDevice)
    }

    @Test
    fun explicitPreferredHeadphonesDisconnectPausesAndClearsPreferred() {
        val decision = AudioOutputs.evaluateDeviceRemoval(
            removed = listOf(btA2dp),
            remaining = listOf(speaker),
            preferredDeviceId = btA2dp.id,
            isCasting = false,
            wantsToPlay = true
        )
        assertTrue(decision.shouldPause)
        assertTrue(decision.clearPreferredDevice)
    }

    @Test
    fun staleRemainingListStillContainingRemovedDeviceStillPauses() {
        val decision = AudioOutputs.evaluateDeviceRemoval(
            removed = listOf(usbHeadset),
            remaining = listOf(speaker, usbHeadset),
            preferredDeviceId = null,
            isCasting = false,
            wantsToPlay = true
        )
        assertTrue(decision.shouldPause)
    }

    @Test
    fun deviceTypeClassificationDistinguishesExternalMediaFromSpeakerAndSco() {
        assertTrue(AudioOutputs.isExternalMediaOutputType(AudioDeviceInfo.TYPE_WIRED_HEADPHONES))
        assertTrue(AudioOutputs.isExternalMediaOutputType(AudioDeviceInfo.TYPE_WIRED_HEADSET))
        assertTrue(AudioOutputs.isExternalMediaOutputType(AudioDeviceInfo.TYPE_USB_HEADSET))
        assertTrue(AudioOutputs.isExternalMediaOutputType(AudioDeviceInfo.TYPE_USB_DEVICE))
        assertTrue(AudioOutputs.isExternalMediaOutputType(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP))
        assertTrue(AudioOutputs.isExternalMediaOutputType(AudioDeviceInfo.TYPE_BLE_HEADSET))
        assertTrue(AudioOutputs.isExternalMediaOutputType(AudioDeviceInfo.TYPE_BLE_SPEAKER))
        assertTrue(AudioOutputs.isExternalMediaOutputType(AudioDeviceInfo.TYPE_HEARING_AID))

        assertFalse(AudioOutputs.isExternalMediaOutputType(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER))
        assertFalse(AudioOutputs.isExternalMediaOutputType(AudioDeviceInfo.TYPE_BUILTIN_EARPIECE))
        assertFalse(AudioOutputs.isExternalMediaOutputType(AudioDeviceInfo.TYPE_BLUETOOTH_SCO))
        assertFalse(AudioOutputs.isExternalMediaOutputType(AudioDeviceInfo.TYPE_REMOTE_SUBMIX))
        assertFalse(AudioOutputs.isExternalMediaOutputType(AudioDeviceInfo.TYPE_TELEPHONY))

        assertTrue(AudioOutputs.isBuiltinSpeakerType(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER))
        assertTrue(AudioOutputs.isBuiltinSpeakerType(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER_SAFE))
        assertFalse(AudioOutputs.isBuiltinSpeakerType(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP))
    }
}
