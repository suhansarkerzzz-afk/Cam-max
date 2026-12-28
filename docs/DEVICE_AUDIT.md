# Cam Max — Device Audit

**Status:** In progress — on-device ADB evidence required  
**Target reported by user:** Redmi Note 10 5G / POCO M3 Pro 5G family  
**Reported properties:** `ro.product.device=camellia`, model `M2103K19PI`, hardware SKU `camelliap`, RAM 6 GB, ROM reported as Infinity-X 4.3.

## 1. Verified hardware baseline

Based on Xiaomi's published Redmi Note 10 5G specifications and the camellia device-tree documentation:

- SoC: MediaTek Dimensity 700 (MT6833)
- GPU: Arm Mali-G57 MC2
- Rear cameras: 48 MP main + 2 MP macro + 2 MP depth
- Front camera: 8 MP
- Officially listed rear video modes: 1080p/30fps and 720p/30fps; 720p/120fps slow motion
- Officially listed front video modes: 1080p/30fps and 720p/30fps
- The device family includes multiple regional/model variants. The reported model `M2103K19PI` is listed as POCO M3 Pro 5G (India), SKU `camelliap`, in the referenced device-tree documentation.

Sources:
- https://www.mi.com/global/product/redmi-note-10-5g/specs/
- https://github.com/cristidclxvi/android_device_xiaomi_camellia

## 2. Important identity / ROM verification

The user previously reported:
- `ro.product.device=camellia`
- `ro.product.model=M2103K19PI`
- `ro.boot.product.hardware.sku=camelliap`
- ROM name: Infinity-X 4.3

A publicly indexed Infinity-X 4.3 announcement found during this audit names the Redmi Note 10 `mojito/sunny` build, not `camellia`. This does **not** prove what is installed on the user's phone; it means the installed build fingerprint and vendor/device properties must be checked before making ROM-specific assumptions.

Do not flash, modify, or recommend replacing ROM, vendor, kernel, HAL, or root modules as part of this audit.

## 3. Pending on-device evidence

The following are **not yet verified**:
- Android version / SDK level
- Exact ROM build fingerprint and build ID
- Active camera IDs and physical camera mapping
- Camera2 hardware level and supported capability flags
- Available JPEG/YUV/RAW stream sizes
- RAW/DNG output support
- Manual sensor, manual focus, manual white-balance support
- Exposure-time and ISO ranges
- High-speed video sizes and frame-rate ranges
- Video stabilization modes
- Logical multi-camera support
- Camera service / HAL diagnostic state
- Root manager (Magisk / KernelSU / APatch), if any

## 4. ADB collection commands

Run these in Windows PowerShell with the phone connected and USB debugging authorized. These commands only read device information and save reports on the PC; they do not change the phone.

```powershell
adb devices
adb shell getprop ro.product.device
adb shell getprop ro.product.model
adb shell getprop ro.boot.product.hardware.sku
adb shell getprop ro.build.fingerprint
adb shell getprop ro.build.display.id
adb shell getprop ro.build.version.release
adb shell getprop ro.build.version.sdk
adb shell getprop ro.vendor.build.fingerprint
adb shell getprop ro.bootimage.build.fingerprint
adb shell dumpsys media.camera > cam-max-camera-service.txt
adb shell getprop > cam-max-getprop.txt
```

Send the command output and the two text files. The camera service dump is useful diagnostic evidence, but it may not expose every Camera2 characteristic. A dedicated Camera2 capability report from an on-device diagnostic app may still be needed.

## 5. Audit decision rules

- Do not advertise RAW, 60fps, stabilization, manual controls, or extra camera IDs until device-reported capabilities confirm them.
- Treat Xiaomi's published camera/video modes as manufacturer baseline, not proof that every third-party Camera2 stream is exposed by the current ROM.
- Test each physical camera independently where the API exposes it.
- Keep unsupported features hidden or clearly marked unavailable.
- Keep all root actions optional and read-only during this audit.
- Do not mark the audit complete until the on-device evidence has been reviewed.
