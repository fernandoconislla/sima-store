# SIMA Store

<img width="340" alt="SIMA Store — green brand logo" src="public/brand/logo-dark.svg" />

**SIMA Store** is an intentionally vulnerable Android application designed to practice identifying, exploiting, and analyzing mobile application security weaknesses aligned with **OWASP Mobile Top 10:2024**.

It simulates a digital video game store where customers can browse games, purchase fictional activation keys, view their orders, and manage a personal game library.

> **Warning:** This application contains intentional security vulnerabilities. Run it only in controlled, isolated lab environments. Do not expose the backend to the Internet or use real credentials, payment information, or activation keys.

<p align="center">
  <img src="screenshots/store.webp" alt="SIMA Store catalog" width="30%" />
  <img src="screenshots/pin.webp" alt="SIMA Store PIN verification" width="30%" />
  <img src="screenshots/activation-key.webp" alt="SIMA Store digital activation key" width="30%" />
</p>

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

The following three steps take you from a clean environment to a running SIMA Store lab. **Kali Linux in VirtualBox is recommended**, but you can also run Docker and Android Studio on the same computer. Android runs in an emulator or on a compatible device; the backend runs in Docker.

### 1. Backend Installation

Install Docker Engine and Docker Compose on your Kali Linux machine. For example, on a Debian-based Kali installation:

```bash
sudo apt update
sudo apt install -y docker.io docker-compose-plugin
sudo systemctl enable --now docker
```

If your Kali package repository does not provide `docker-compose-plugin`, install a supported Compose implementation and verify that `sudo docker compose version` works before continuing.

Clone the project **on the machine where Docker will run** and start the FastAPI + SQLite backend:

```bash
git clone https://github.com/fernandoconislla/sima-store.git
cd sima-store
sudo docker compose up -d --build
```

Confirm that the container is running and that the API responds:

```bash
sudo docker compose ps
curl http://127.0.0.1:8100/api/games
```

You can also open **http://127.0.0.1:8100/api/docs** in Kali to access Swagger UI. The backend uses TCP port **8100** and retains its SQLite data in a Docker volume.

Useful maintenance commands:

```bash
sudo docker compose logs -f
sudo docker compose down
```

To intentionally erase the lab's database and purchases, run `sudo docker compose down --volumes`. **This deletes the persistent lab data.**

### 2. Android APK Installation and Deployment

Install **Android Studio** on the host computer (or the computer that will run the emulator). You can use the same repository clone as the backend on a single-machine installation, or clone the repository separately on your Android Studio computer.

1. In Android Studio, select **Open** and choose the repository's **`android/`** directory, **not** the repository root.
2. Allow Gradle synchronization to finish and install any missing Android SDK or build tools suggested by Android Studio.
3. Open **Device Manager**, create a virtual Android phone, download a compatible system image and start the emulator.
4. Choose the **`app`** run configuration, select the running emulator and click **Run**. Android Studio builds the debug APK, installs it and launches SIMA Store.

**Suggested, not mandatory:** a Pixel-series virtual device with a compatible Android image. The current source targets/compiles against **SDK 37** and has **minimum SDK 26**; these are project build/compatibility settings, not a requirement to choose a specific Pixel model or emulator system image. Use an image supported by the application's minimum SDK and your local Android Studio setup. For root and instrumentation exercises, choose a suitable laboratory emulator image.

You may also build the debug APK from a terminal inside `android/`:

```bash
./gradlew :app:assembleDebug
```

The resulting APK is normally generated at `android/app/build/outputs/apk/debug/app-debug.apk` relative to the repository root. Android Studio's **Run** action is the simplest way to build and install it on an emulator. A compatible physical Android device with USB debugging is an alternative.

### 3. Environment Configuration

The Android application must be able to reach the backend on **TCP 8100**. Use the network setup that matches your architecture.

**Option A — Kali Linux in VirtualBox (recommended)**

In VirtualBox, configure the Kali VM with **Adapter 1: NAT** (for internet access) and **Adapter 2: Host-only Adapter** (for communication with the host). Start Kali and find the VM's reachable Host-only IPv4 address:

```bash
ip -4 addr
```

Use the address assigned to **Kali's Host-only interface**, not the NAT address, Docker container address or host computer address. For example, Kali could use `192.168.56.101`, but your actual IP may differ. From the host computer's browser, open `http://<KALI_IP>:8100/api/games` to test connectivity. Check the emulator browser as well if necessary.

**Option B — Android Studio and Docker on the same computer**

With the standard Android Studio emulator, the host machine is normally reachable at **`10.0.2.2:8100`**, provided Docker publishes port 8100 on that host. This address is for the standard emulator-to-host route; use the actual reachable IP when testing on a physical device or a different emulator/network configuration.

**Connect SIMA Store**

1. Launch the installed app. If no server has been saved, it opens **Lab** on first launch.
2. In the server address field, enter **`<SERVER_IP>:8100`** (for example, `192.168.56.101:8100` for Kali Host-only, or `10.0.2.2:8100` for a local Android emulator).
3. Tap **Connect**. The app checks `GET /api/games` before saving the address. If the check fails, the candidate address is not saved; review the IP, port, Docker container and VM network configuration.
4. Once connected, the app opens **Store**. Verify that the game catalog loads, then sign in with a demo account to test Orders and the PIN-protected Library.

**Important:** do not enter `localhost` or `127.0.0.1` in the Android app when the backend is running on Kali or the emulator host; these refer to the Android device itself. An already configured app may open Store with cached data while offline, so **seeing cached games is not proof of live backend connectivity**. Check Lab's verified connection status or load `GET /api/games` directly.

The environment is ready when Docker serves the API, Android Studio launches the app and **Lab** confirms a successful server connection.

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

### Lab 8 — Debuggable production-style build

An Android application is distributed using a release-like build.

Could its configuration still allow debugging?

### Lab 9 — Accessing a protected screen

The game library asks for a PIN before displaying purchased activation keys.

Could the same protected screen be reached through another Android entry point?

---

## M9:2024 — Insecure Data Storage

### Lab 10 — Recovering session data

SIMA Store keeps customers signed in between app launches.

Could sensitive authentication data be recovered from local storage?

---

## M10:2024 — Insufficient Cryptography

### Lab 11 — Recovering encrypted game licenses

Purchased activation keys are stored in an encrypted file on the device.

Could an attacker recover the protected information by analyzing the APK and the locally stored data?

---

## Credits

SIMA Store is an intentionally vulnerable Android application created by [Fernando Conislla](https://www.linkedin.com/in/fernando-conislla-murguia/) for educational purposes.
