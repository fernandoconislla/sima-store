# SIMA Store

<img width="340" alt="SIMA Store — green brand logo" src="public/brand/logo-dark.svg" />

**SIMA Store** is an intentionally vulnerable Android application designed to practice identifying, exploiting, and analyzing mobile application security weaknesses aligned with **OWASP Mobile Top 10:2024**.

It simulates a digital video game store where customers can browse games, purchase fictional activation keys, view their orders, and manage a personal game library.

> **Warning:** This application contains intentional security vulnerabilities. Run it only in controlled, isolated lab environments. Do not expose the backend to the Internet or use real credentials, payment information, or activation keys.

---

## Contents

- [Requirements](#requirements)
- [Architecture](#architecture)
- [Installation and Deployment](#installation-and-deployment)
- [Initial Credentials](#initial-credentials)
- [OWASP Mobile Top 10:2024 Scenarios](#owasp-mobile-top-102024-scenarios)
- [Walkthrough](#walkthrough)

---

## Requirements

**Oracle VirtualBox with Kali Linux** is the recommended lab setup. Run Kali in a virtual machine and use **Android Studio with an Android emulator** on the host computer.

- Kali Linux in Oracle VirtualBox with Docker Engine and Docker Compose
- Android Studio with the Android SDK, emulator and an installed Android system image
- A network connection from the Android emulator to Kali Linux on TCP port **8100**
- ADB and JADX for the mobile security labs

**Recommended VirtualBox network:** configure **Adapter 1: NAT** for Kali's Internet access and **Adapter 2: Host-only Adapter** for a private connection between Kali and the host computer. This keeps the intentionally vulnerable backend off the physical LAN by default. Bridged networking is an alternative if the user's setup requires it, but is not recommended for the default lab.

Docker installation and startup commands are provided in **Step 1 — Backend Installation** below.

---

## Architecture

SIMA Store consists of an Android application and a Docker-hosted **FastAPI backend with SQLite**. The app communicates with the backend over HTTP on port **8100**. Two deployment architectures are supported.

### VirtualBox — Recommended

Run **Android Studio and the Android emulator** on the host computer, with **Kali Linux in VirtualBox** hosting the Docker container. Use a NAT adapter for Internet access and a Host-only adapter for communication with the Android app.

<p align="center">
  <img src="assets/architecture-virtualbox.svg" alt="SIMA Store architecture with Android Studio on the host and Docker inside a Kali Linux VirtualBox VM" width="90%" />
</p>

### Local — Alternative

Run **Android Studio, the Android emulator, and Docker** on the same computer, without a virtual machine. The Android emulator can reach the host backend at `10.0.2.2:8100`.

<p align="center">
  <img src="assets/architecture-local.svg" alt="SIMA Store architecture with Android Studio and Docker on the same computer" width="90%" />
</p>

You can adapt either architecture to your own lab environment, provided the Android app can reach the backend on port **8100**.

---

## Installation and Deployment

This lab has **three installation stages**: deploy the backend in Kali Linux, install the Android application with Android Studio, and connect both components. The recommended setup is **Kali Linux in VirtualBox** and **Android Studio on the host computer**.

### 1. Backend Installation

**Install Docker and Docker Compose on Kali Linux**

```bash
sudo apt update
sudo apt install -y docker.io docker-compose
sudo systemctl enable docker --now
sudo docker compose version
```

These commands follow the Docker setup used in our other labs. If `docker compose version` is unavailable, install the Compose v2 plugin following the [Docker documentation](https://docs.docker.com/compose/install/linux/) before proceeding.

**Download the project**

```bash
git clone https://github.com/fernandoconislla/sima-store.git
cd sima-store
```

**Build the backend**

```bash
sudo docker compose build
```

This builds the FastAPI backend image. For a complete rebuild, use `sudo docker compose build --no-cache`.

**Start the backend**

```bash
sudo docker compose up -d
```

You can also build and start it with one command: `sudo docker compose up -d --build`.

**Verify the installation**

From Kali, open **http://127.0.0.1:8100/api/docs** for Swagger or **http://127.0.0.1:8100/api/games** for the game catalog. The backend should return catalog data on **port 8100**.

**Stop or reset**

```bash
sudo docker compose down
```

To delete the stored lab database and start from scratch:

```bash
sudo docker compose down --volumes
```

> **Warning:** `down --volumes` permanently deletes saved lab data. The ordinary `down` command preserves the SQLite volume.

### 2. Android APK Installation and Deployment

**Download a prebuilt APK (no Android Studio required for installation)**

After each successful Android CI build, the same installable debug APK is committed at two repository paths:

- [`sima-store.apk`](sima-store.apk) — repository root, as requested.
- [`android/apk/SIMA-Store.apk`](android/apk/SIMA-Store.apk) — Android distribution directory.

Both files are identical copies of `android/app/build/outputs/apk/debug/app-debug.apk`. They are generated by CI after the build and unit tests, not manually edited. If a recent commit has not yet completed CI, the repository copies may still reflect the previous successful build.



The Android CI workflow builds and tests `app-debug.apk` and publishes it under the artifact name **`sima-store-debug-apk`**. Open [Android build and unit tests](https://github.com/fernandoconislla/sima-store/actions/workflows/android.yml), select the most recent **successful** workflow run, and download the artifact from **Artifacts**. Extract the ZIP to obtain `app-debug.apk`, then install it on an Android device or emulator (Android 8.0 / API 26 or newer). GitHub may require sign-in to download Actions artifacts. Artifacts expire after 90 days; a permanent public release would require publishing a tagged GitHub Release.

The Docker container remains **backend-only**. The APK is distributed separately from GitHub Actions; it is never built inside FastAPI or committed to the Git source tree. This APK is intentionally vulnerable and should be installed only on a lab device.


**Download and open the Android project**

Install [Android Studio](https://developer.android.com/studio) on your computer. If you already cloned the project on your host, use that copy; otherwise download it:

```bash
git clone https://github.com/fernandoconislla/sima-store.git
```

In Android Studio, choose **Open** and select the **`sima-store/android/`** directory. Wait for Gradle synchronization and install any SDK components requested by Android Studio.

**Create an Android emulator**

1. Open **Device Manager → Create Virtual Device**.
2. Choose a phone profile (for example, Pixel) and a compatible Android system image.
3. Download the image, create the emulator and start it.

**Suggested configuration, not a mandatory emulator specification:** use a recent Pixel profile. The project currently uses **compile/target SDK 37**, **minimum SDK 26** and **Java 17**. Android Studio should install the required *build* SDK automatically; the emulator can use another compatible Android version. A debug-capable image is useful for the mobile security exercises.

**Build and install SIMA Store**

Select the **app** run configuration, choose the running emulator and click **Run**. Android Studio builds, installs and launches the APK.

Alternatively, build the APK from the `android/` directory:

```bash
# Linux/macOS
./gradlew :app:assembleDebug
```

On Windows PowerShell, use `./gradlew.bat :app:assembleDebug` (or `.\gradlew.bat :app:assembleDebug`). The APK is generated at `android/app/build/outputs/apk/debug/app-debug.apk` relative to the repository root.

When installed, SIMA Store opens **Lab** if no backend has been configured. The app may open without a server connection; configure it in the next stage.

### 3. Environment Configuration

**Find the server address**

Use the address that matches your setup:

| Setup | Address to enter in SIMA Store |
| --- | --- |
| **Kali Linux in VirtualBox (recommended)** | Kali's **Host-only IPv4** followed by `:8100` (example: `192.168.56.101:8100`) |
| **Docker and Android Studio on the same computer** | `10.0.2.2:8100` (standard Android Studio emulator) |

For **VirtualBox**, enable **NAT** (Adapter 1) and **Host-only Adapter** (Adapter 2) for the Kali VM. Find Kali's Host-only IP:

```bash
ip -4 addr
```

Use the address assigned to **Kali**, not the host computer or Docker. The example IP above may differ on your system.

**Connect to the lab**

1. Start SIMA Store. On first launch without a saved server, the app opens **Lab** automatically.
2. Enter the server address in **IP:PORT** format.
3. Tap **Connect**. The app verifies `GET /api/games` before saving the address, then stays in **Lab** and displays **Connection successful**. Open **Store** from the navigation bar when ready.

**Confirm the connection:** verify that **Lab** reports **Connected**. A cached Store catalog alone does not confirm connectivity.

If connection fails, first open `http://<SERVER_IP>:8100/api/games` in the host computer's browser (for the local emulator setup, use `http://127.0.0.1:8100/api/games` on the host). Check the backend and VM network if it does not respond. Do not enter `localhost` or `127.0.0.1` inside Android: those addresses refer to Android itself.

---

## Lab Features

SIMA Store includes a catalog of **20 fictional game offers**, a **PS5-only storefront**, demo checkout and activation keys, customer orders, and a **PIN-protected Library**. Game cover images come from the FastAPI backend and are cached locally for offline browsing; a cache miss shows a neutral placeholder. Offline content does not prove a live server connection.

---

## Initial Credentials

The lab includes fictional demo accounts.

| Account | Email | Password |
| --- | --- | --- |
| Alice | `alice@sima-store.test` | `SimaStoreDemo!` |
| Bob | `bob@sima-store.test` | `SimaStoreDemo!` |

Each account creates its own **four-digit Library PIN** on first access; there is no default PIN.

To restore the demo data, use **Lab → Reset Lab Data** in the Android app. This also clears local lab data and sessions.

---

# OWASP Mobile Top 10:2024 Scenarios

## M1:2024 — Improper Credential Usage

### Lab 1 — Exposed service credentials

SIMA Store lets users validate their purchased game licenses.

Could the mobile application reveal credentials that allow the validation service to be accessed outside the app?

---

## M2:2024 — Inadequate Supply Chain Security

### Lab 2 — Vulnerable third-party components

The Android application depends on external software libraries.

Could an outdated component introduce a known security risk?

---

## M3:2024 — Insecure Authentication/Authorization

### Lab 3 — Library PIN protection

Customers protect their game library using a four-digit PIN.

Can an attacker overcome this verification through repeated attempts?

---

## M4:2024 — Insufficient Input/Output Validation

### Lab 4 — Unexpected results from game search

SIMA Store allows customers to search its game catalog, including previously downloaded data while offline.

Could a crafted search reveal information that was not intended to appear in the catalog?

---

## M5:2024 — Insecure Communication

### Lab 5 — Intercepting mobile communication

The Android application communicates with its backend over the network.

Under a controlled HTTPS test setup, could an intermediary inspect requests that the app is expected to protect?

---

## M6:2024 — Inadequate Privacy Controls

### Lab 6 — Personal information exposure

The app retrieves customer profile information after login.

Could personal information be exposed outside the intended account screen?

---

## M7:2024 — Insufficient Binary Protections

### Lab 7 — Bypassing device security checks

SIMA Store applies a device security check before showing selected account information.

Can the restriction be bypassed without modifying the installed APK?

---

## M8:2024 — Security Misconfiguration

### Lab 8 — Accessing a protected screen

The game library asks for a PIN before displaying purchased activation keys.

Could the same protected screen be reached through another Android entry point?

---

## M9:2024 — Insecure Data Storage

### Lab 9 — Recovering session data

SIMA Store keeps customers signed in between app launches.

Could sensitive authentication data be recovered from local storage?

---

## M10:2024 — Insufficient Cryptography

### Lab 10 — Recovering encrypted game licenses

Purchased activation keys are stored in an encrypted file on the device.

Could an attacker recover the protected information by analyzing the APK and the locally stored data?

---

## Walkthrough

The [OWASP Mobile Top 10:2024 walkthrough](WALKTHROUGH.md) documents the intended security exercises and available evidence. **A scenario being present in the source code does not mean that its exploit has been validated on an emulator.** The walkthrough distinguishes observed results from pending tests.

---

## Credits

SIMA Store is an intentionally vulnerable Android application created by [Fernando Conislla](https://www.linkedin.com/in/fernando-conislla-murguia/) for educational purposes.
