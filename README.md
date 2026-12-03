# PinLock — Phase 1
Appearance-only Samsung SystemUI LSPosed prototype. Target reference: 829 × 1856. Key diameter 156, X pitch 207, Y pitch 200.5. Native PIN verification, click listeners, accessibility, lockout, emergency and biometric behavior are not replaced. No credentials are read or logged.
## Build
GitHub Actions → Build Phase 1 → latest run → APK artifact. Debug signing only. The standalone preview is explicitly labeled non-interactive.
## Limits
On-device testing is required. Native layout adjustments are restricted to recognized portrait Samsung PIN keypad hierarchies with sufficient measured space. Native header, PIN dots, emergency button and final row controls remain Samsung for now. Glass appearance is a placeholder, not live refraction. Custom motion is out of scope. Disable module in LSPosed if needed.
