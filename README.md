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

Follow **three stages in order**: deploy the backend, build and install the Android application, then configure the connection between them. This guide uses **Kali Linux inside VirtualBox + Android Studio on the host** as the recommended setup, with an alternative for Docker and Android Studio on one computer.

> **Lab safety:** this project intentionally contains insecure components. Keep the backend on an isolated lab network; do not forward TCP 8100 to the public Internet. All credentials and activation keys are fictional.

### 1. Backend Installation

The backend is a **Python/FastAPI API with SQLite**, packaged in a Docker container. You do not need to install Python, FastAPI or SQLite manually on Kali when using Docker.

**1.1 — Prepare Kali Linux**

Open a Kali terminal and update the package metadata:

```bash
sudo apt update
```

The guide assumes the usual Kali command-line utilities are available. It does not require a separate Git installation step.

**1.2 — Install Docker Engine**

If Docker is not installed, install the container engine from Kali's packages, then start and enable the service:

```bash
sudo apt install -y docker.io
sudo systemctl enable --now docker
```

Check the engine is working:

```bash
sudo systemctl status docker --no-pager
sudo docker --version
sudo docker info
```

The service should be **active (running)** and `docker info` should finish without an error. Use `sudo docker` for this guide; changing Docker group permissions is not necessary.

**1.3 — Install Docker Compose**

SIMA Store uses **Docker Compose with the command `docker compose`** (with a space). Install the Compose CLI plugin if it is available in your configured APT repositories:

```bash
sudo apt install -y docker-compose-plugin
sudo docker compose version
```

If the plugin package cannot be found, **do not continue until `sudo docker compose version` works**. Kali repositories and installations differ; install Compose using the [official Docker Compose plugin instructions](https://docs.docker.com/compose/install/linux/) and, where necessary, the [official Docker Engine instructions for Kali](https://www.kali.org/docs/containers/installing-docker-on-kali/). The older executable `docker-compose` (with a hyphen) is **not the same command** used in the examples below.

**1.4 — Download the project**

Clone the repository on the machine where Docker will run:

```bash
git clone https://github.com/fernandoconislla/sima-store.git
cd sima-store
```

Confirm you are in the repository root and the Compose file is present:

```bash
ls
sudo docker compose config
```

The repository root contains `compose.yaml` and `Dockerfile`. If you already cloned the project, instead enter the directory and optionally retrieve the newest changes:

```bash
cd ~/sima-store
git pull origin main
```

The `~/sima-store` location is an example; use the directory where you actually cloned the project. Pulling while the app is being modified locally may require resolving Git changes first.

**1.5 — Build the Docker image**

From the repository root:

```bash
sudo docker compose build
```

This builds the `sima-store-python:latest` image from the provided Dockerfile. For a deliberate clean rebuild (usually unnecessary):

```bash
sudo docker compose build --no-cache
```

**1.6 — Start the backend**

```bash
sudo docker compose up -d
```

For the first installation, you can also combine build and startup:

```bash
sudo docker compose up -d --build
```

The `-d` flag starts the container in the background, so you can close the terminal without stopping it.

**1.7 — Verify deployment**

```bash
sudo docker compose ps
sudo docker compose logs --tail=50 api
curl -i http://127.0.0.1:8100/api/games
```

Expected: the `api` service is running, port **8100** is published, and the games endpoint responds with **HTTP 200** and JSON catalog data. After the health check completes, the container should report a healthy status.

In a browser **inside Kali**, open:

| Service | Local address |
| --- | --- |
| FastAPI catalog | [http://127.0.0.1:8100/api/games](http://127.0.0.1:8100/api/games) |
| Swagger documentation | [http://127.0.0.1:8100/api/docs](http://127.0.0.1:8100/api/docs) |
| OpenAPI contract | [http://127.0.0.1:8100/api/openapi.json](http://127.0.0.1:8100/api/openapi.json) |

The backend is now installed. **Do not use Kali's `localhost` address in the Android app**; network configuration is covered in Step 3.

**1.8 — Stop, restart, update or reset**

Run these commands from the repository root:

| Task | Command |
| --- | --- |
| View live logs | `sudo docker compose logs -f api` |
| Stop the service | `sudo docker compose stop` |
| Start an existing stopped service | `sudo docker compose start` |
| Restart the service | `sudo docker compose restart` |
| Remove the container and network (keep the data volume) | `sudo docker compose down` |
| Update the source | `git pull origin main` |
| Rebuild and deploy after updating | `sudo docker compose up -d --build` |
| **Permanently delete this lab's database volume** | `sudo docker compose down --volumes` |

**Important:** `Ctrl+C` while following logs only stops the log viewer; it does not stop a backend started using `-d`. The `down --volumes` command deletes the stored accounts, purchases and database for this Compose project. Do not run it unless you deliberately want a fresh database. You can use the in-app **Lab → Reset Lab Data** option later for the educational reset workflow.

### 2. Android APK Installation and Deployment

The Android application is a **Java/XML Android Studio project**, not a Docker application. Android Studio and an emulator run on your host computer; Kali continues serving the backend.

**2.1 — Install Android Studio**

Download Android Studio from [developer.android.com/studio](https://developer.android.com/studio) and install it using the installer for your operating system. During first-run setup, allow Android Studio to download the Android SDK, platform tools, emulator and any requested Gradle/build dependencies.

You will need:
- Android Studio and an installed Android SDK.
- An Android Emulator system image, **or** a compatible physical Android device with USB debugging enabled.
- Enough disk space and host memory for the IDE, emulator and Gradle build.
- A network path between your emulator/device and the backend (configured in Step 3).

**Recommended, not mandatory:** select a recent Pixel phone profile in Android Studio's Device Manager and a compatible emulator image. A **Google APIs** image is a convenient general-purpose choice; for exercises involving root checks and Frida, an appropriate debug-capable emulator image may be preferable. **No specific Pixel model or Android image version is compulsory.**

The current project **compiles against and targets SDK 37** and supports **Android API 26 or later**. These are the project's actual build settings. Let Android Studio install the required compile SDK; they do **not** mean the emulator must run Android 37. Java 17 is used by the project; use the JDK configured by Android Studio/Gradle.

**2.2 — Download the Android source on the host**

If Kali is in a VirtualBox VM, the host computer needs its **own local copy** of the repository (unless you already have a shared checkout). Clone it using Git in a terminal or through Android Studio's version-control interface:

```bash
git clone https://github.com/fernandoconislla/sima-store.git
```

If you have already cloned it, update your working copy when appropriate:

```bash
git pull origin main
```

The Android project is **`sima-store/android/`**. Do not open only an APK as a source project or select the `sima-store` repository root as the Gradle project.

**2.3 — Open and synchronize the project**

1. Start Android Studio.
2. Select **Open** (or **File → Open**).
3. Choose the local **`sima-store/android`** folder.
4. Trust the source only if it is the repository you intended to use.
5. Allow **Gradle Sync** to finish. If prompted, install the missing SDK platform, build tools or Gradle-related components.
6. Check **Build** output for errors before moving on.

The Android project downloads its Gradle dependencies on the first build, so internet access is useful during setup.

**2.4 — Create and start an Android emulator**

1. In Android Studio, open **Tools → Device Manager**.
2. Select **Create Virtual Device** (or the equivalent creation option in your Android Studio version).
3. Choose a phone hardware profile, for example a Pixel model.
4. Choose and install a compatible Android system image. The image must support the app's minimum API level (**26**).
5. Finish device creation and click **Start/Play** to boot the emulator.
6. Wait for Android to complete startup.

You can use another compatible virtual device or a physical phone; the suggested Pixel is **not a hard requirement**.

**2.5 — Build, deploy and launch the APK**

In Android Studio:

1. Select the **`app`** run configuration.
2. Select the running emulator in the target-device list.
3. Click **Run** (the green play icon).
4. Allow Android Studio to compile the project, install the APK and launch **SIMA Store**.

Optional command-line build from the **`android/`** directory:

On **Windows PowerShell**:

```powershell
.\gradlew.bat :app:assembleDebug
```

On **Linux/macOS**:

```bash
./gradlew :app:assembleDebug
```

The generated debug APK is located at:

```text
sima-store/android/app/build/outputs/apk/debug/app-debug.apk
```

You may install it on a running emulator using the platform-tools `adb` command (from the repository root):

```bash
adb devices
adb install -r android/app/build/outputs/apk/debug/app-debug.apk
```

On Windows, run `adb` in PowerShell if Android SDK Platform-Tools is on your `PATH`, or use Android Studio's **Run** button instead. An `emulator` entry in `adb devices` confirms ADB can see the virtual device; the installed SIMA Store icon confirms installation. **Installation is not yet backend connectivity**—continue to Step 3.

**2.6 — Basic installation checks**

- SIMA Store opens and displays its navigation.
- On a clean installation without a saved server, it opens the **Lab** screen for configuration.
- If Android Studio reports a compile/Gradle error, fix the displayed dependency or SDK issue before troubleshooting the backend.
- If the emulator is missing, confirm it is started in Device Manager and detected by `adb devices`.
- If you are upgrading an existing installation, stored server settings may remain. Clear app data only if you intentionally need to simulate first launch; doing so erases local lab progress.

### 3. Environment Configuration

You now have two running components: **FastAPI in Docker** and **SIMA Store on Android**. This stage establishes and verifies network connectivity, then saves the backend address in the application's **Lab** screen.

**3.1 — Choose your lab architecture**

**Option A — Kali in VirtualBox (recommended).** Android Studio and the emulator run on your host operating system. Kali runs in VirtualBox and hosts the Docker container. Configure the Kali VM's network while it is powered off:

1. In **VirtualBox → Kali VM → Settings → Network**, enable **Adapter 1: NAT** for Kali's internet access.
2. Enable **Adapter 2: Host-only Adapter** and select an existing host-only network. This provides a private host–VM connection. If there is no host-only network, create one using VirtualBox's networking tools.
3. Boot Kali and confirm Docker is running as shown in Step 1.
4. In Kali, display its IPv4 addresses:

```bash
ip -4 addr
```

Identify the IPv4 on **Kali's Host-only interface**, not the NAT or Docker interface. For illustration, **Kali** might be `192.168.56.101` and the **host computer** `192.168.56.1`; your addresses may be different. Use Kali's address. Host-only network adapters sometimes require DHCP configuration or a static address; verify the VM actually received a reachable IPv4.

**Option B — Docker and Android Studio on the same computer.** If the backend listens on the development host and you use the **standard Android Emulator**, the special address **`10.0.2.2`** refers to the host's loopback interface. Connect the app to **`10.0.2.2:8100`**. This address is **not** Kali's IP in the VirtualBox architecture. A physical phone needs a reachable address of the backend host instead.

**3.2 — Check backend accessibility before configuring the app**

In Kali, confirm the backend works locally:

```bash
sudo docker compose ps
curl -i http://127.0.0.1:8100/api/games
```

For **VirtualBox Option A**, open this address in the **host computer's** browser, replacing the example with Kali's actual Host-only IP:

```text
http://192.168.56.101:8100/api/games
```

The catalog should return JSON. If the host browser cannot reach Kali, inspect the Host-only adapter, Kali's actual IP, port publishing (`sudo docker compose ps`) and any VM firewall. Do not attempt to connect the Android app before resolving host-to-VM connectivity.

For **Option B**, verify `http://127.0.0.1:8100/api/games` on the host, then use the Android emulator browser with `http://10.0.2.2:8100/api/games`.

For either option, testing the URL in the **emulator's browser** is an additional useful check that the Android network can reach the API. If the host can connect but the emulator cannot, examine emulator networking or proxy settings.

**3.3 — Configure SIMA Store in Lab**

1. Launch **SIMA Store** in the emulator.
2. Navigate to **Lab**. A clean installation without a saved address opens Lab automatically.
3. Enter the backend address in **IP:PORT** format:
   - VirtualBox example: `192.168.56.101:8100` (**replace with Kali's real Host-only IPv4**).
   - Same-computer Android Emulator: `10.0.2.2:8100`.
4. Select **Connect**. SIMA Store performs a **`GET /api/games`** availability check before saving a new server address.
5. When the check succeeds, the app enables the connection and navigates to **Store**. Open **Lab** again if you want to verify the live connection indicator.

Do **not** enter `localhost:8100` or `127.0.0.1:8100` in Android for a backend running outside Android: both refer to Android's own loopback. If a candidate backend is unreachable, the app keeps the previous working server address instead of saving the invalid one.

**3.4 — Confirm the full application flow**

1. In **Lab**, verify that backend availability reports **Connected** rather than merely showing a remembered IP.
2. In **Store**, verify the games load from the backend.
3. Open **Account** and sign in using one of the fictional demo accounts listed below.
4. Visit **Orders** and **Library**. For Library, create your own four-digit PIN on the first entry and verify that the protected flow opens after PIN entry.
5. Return to **Lab** to confirm the connection remains available. If testing offline behavior intentionally, switch the backend connection off and use only cached content.

**Important:** Store can show previously cached games when the server is offline. **A populated catalog alone does not prove live connectivity.** Check the verified status in Lab or the actual backend request. The **Connect to Server** control affects the app's backend access; it does not switch Android's Wi-Fi on or off.

**3.5 — Troubleshooting checklist**

| Symptom | What to check |
| --- | --- |
| `docker: 'compose' is not a docker command` | Docker Compose plugin not installed or not discoverable by the invoking user; complete Step 1.3 |
| Docker service unavailable | `sudo systemctl status docker`; start the service and inspect logs |
| `curl` fails inside Kali | `sudo docker compose ps` and `sudo docker compose logs --tail=50 api`; confirm port 8100 is published |
| Host computer cannot connect to Kali | VirtualBox Host-only adapter, Kali Host-only IP, guest firewall and host route |
| Host connects, Android does not | Android emulator browser, actual backend IP, port 8100 and proxy/network settings |
| App shows **Disconnected** | Check the backend response with `GET /api/games`, then retry **Connect** |
| Store shows games but backend is stopped | Offline cached catalog; verify connection status in **Lab** |
| Android build fails | SDK components, Gradle Sync, JDK configuration and Android Studio's build output |
| Library prompts for a PIN | Expected behavior: create or verify the local PIN; there is no shared default PIN |

**Success criteria:** Docker serves the API on port 8100, the APK launches in Android, **Lab** verifies connectivity, and authenticated features work with the supplied fictional accounts.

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
