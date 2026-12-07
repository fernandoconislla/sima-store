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

Install Docker on Kali Linux:

```bash
sudo apt update
sudo apt install -y docker.io docker-compose
sudo systemctl enable docker --now
```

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

### 1. Download the project

```bash
git clone https://github.com/fernandoconislla/sima-store.git
cd sima-store
```

### 2. Build the backend

```bash
sudo docker compose build
```

To rebuild from scratch, use `sudo docker compose build --no-cache`.

### 3. Start the backend

```bash
sudo docker compose up
```

The backend runs on port **8100**. Keep this terminal open to see the logs. Press `Ctrl+C` to stop the foreground process.

To stop and remove the container without deleting saved database data:

```bash
sudo docker compose down
```

To delete the lab's Docker volume and reset its stored database:

```bash
sudo docker compose down --volumes
```

> **Warning:** `down --volumes` permanently deletes the lab's saved database and purchases.

### 4. Install the Android app with Android Studio

Use Android Studio on the **host computer** and Kali Linux inside **VirtualBox**. Before starting Kali, open the VirtualBox VM settings under **Network** and configure **Adapter 1 = NAT** and **Adapter 2 = Host-only Adapter**, both enabled.

On the computer where Android Studio is installed:

1. Install **Android Studio** and the Android SDK. The project uses **Android SDK 37**; let Android Studio install any missing SDK and build components when prompted.
2. Select **Open** and choose the cloned repository's **`android/`** folder (not the repository root). Wait for Gradle synchronization to finish.
3. Open **Device Manager → Create Virtual Device**. Choose a phone profile (for example, Pixel) and download a compatible Android system image. Start the emulator.
4. Select the **`app`** run configuration and the running emulator, then click **Run**. Android Studio builds, installs and launches SIMA Store.

A physical Android test device with USB debugging enabled is also supported. **SIMA Store runs on Android; only the backend runs in Docker on Kali Linux.**

---

## How to Access the Lab

From the Kali machine running Docker:

| Component | Address |
| --- | --- |
| Backend API | http://127.0.0.1:8100 |
| Swagger API Documentation | http://127.0.0.1:8100/api/docs |

### Connect the Android app to the backend

1. **Start the backend** on Kali with `sudo docker compose up`. Check that `http://127.0.0.1:8100/api/docs` opens in Kali's browser.
2. **Find Kali's reachable IPv4 address:**

   ```bash
   ip -4 addr
   ```

   In the recommended **VirtualBox NAT + Host-only** setup, use **Kali's Host-only IPv4 address** (often on a second interface), **not its NAT address**, a Docker-internal address, or the host computer's own Host-only address. For example, Kali might be `192.168.56.101` and the host `192.168.56.1`; these are examples, not guaranteed values.
3. **Check connectivity from the host and Android:** first open `http://<KALI_IP>:8100/api/games` in the host computer's browser. Then visit the same address using the Android emulator's browser. For example: `http://192.168.56.101:8100/api/games`. Both should return catalog data.
4. **Configure SIMA Store:** open **Lab**, enter the server address as `<KALI_IP>:8100` (for example, `192.168.56.101:8100`), and tap **Connect**. The app checks the backend before saving the address. Once connected, open **Store** to browse the catalog.

**Do not use `localhost` or `127.0.0.1` as the server address inside Android:** these point to the Android device, not the Kali VM. If the connection fails, verify that Docker is running, VirtualBox's Host-only adapter is enabled, the host and emulator can reach Kali's Host-only IP, and TCP port **8100** is reachable. A Host-only connection does not itself give Kali Internet access; the separate NAT adapter does.

The app includes a game catalog, shopping cart, order history, and a **Protected Library** where customers access their fictional activation keys. The library asks users to create or enter a local four-digit PIN.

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
