# DSP4800FIR Android

Starter project for an Android USB-host application.

## Current scope (0.1.0)
- Kotlin Android application
- USB host detection
- Target device filter: VID `0483`, PID `5750`
- Displays USB interfaces and endpoints
- Requests Android USB permission
- GitHub Actions workflow builds a debug APK

## Important
This first build is a USB detection diagnostic only. It does **not** send DSP control commands.
The actual command protocol must be verified from a USB capture (for example `DSP4800FIR_USB_Test.pcapng`) before implementing EQ, FIR, crossover, routing, or preset writes.

## Build
GitHub Actions workflow: **Build DSP4800FIR APK**.
Run it manually from the Actions tab or push to `main`.
The APK is published as the workflow artifact `DSP4800FIR-debug-apk`.
