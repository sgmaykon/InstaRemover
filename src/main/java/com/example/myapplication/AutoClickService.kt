package com.example.myapplication

import android.accessibilityservice.AccessibilityService
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class AutoClickService : AccessibilityService() {

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && 
            event.eventType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) return

        val prefs = getSharedPreferences("app_prefs", MODE_PRIVATE)
        val isEnabled = prefs.getBoolean("auto_click_enabled", false)
        val isUninstallRequested = prefs.getBoolean("uninstall_requested", false)
        
        if (!isEnabled || !isUninstallRequested) return

        val rootNode = rootInActiveWindow ?: return
        
        // Log the package name of the current window for debugging
        Log.d("AutoClickService", "Event from package: ${event.packageName}")

        // Check if the dialog contains "Instagram" OR has common uninstall text
        // This is a double-check to ensure we are in the right place
        val hasInstagram = findNodeByText(rootNode, "Instagram") != null
        val hasUninstallText = findNodeByText(rootNode, "desinstalar") != null || 
                              findNodeByText(rootNode, "Uninstall") != null

        if (hasInstagram || hasUninstallText) {
            Log.d("AutoClickService", "Valid target dialog detected!")
            val targetTexts = listOf("OK", "Uninstall", "Desinstalar", "Confirmar", "DESINSTALAR", "SIM")
            for (text in targetTexts) {
                val node = findNodeByText(rootNode, text)
                if (node != null && (node.isClickable || node.parent?.isClickable == true)) {
                    val clickTarget = if (node.isClickable) node else node.parent
                    Log.d("AutoClickService", "Clicking on button with text: $text")
                    clickTarget?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    
                    // IMPORTANT: Reset the flag so we don't click anything else accidentally
                    prefs.edit().putBoolean("uninstall_requested", false).apply()
                    return
                }
            }
        }
    }

    private fun findNodeByText(rootNode: AccessibilityNodeInfo, text: String): AccessibilityNodeInfo? {
        val nodes = rootNode.findAccessibilityNodeInfosByText(text)
        if (nodes != null && nodes.isNotEmpty()) {
            return nodes[0]
        }
        return null
    }

    override fun onInterrupt() {}
}