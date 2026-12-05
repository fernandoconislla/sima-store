# SIMA Store

<img width="150" alt="SIMA Store" src="public/brand/controller-v2.svg" />

**SIMA Store** is an intentionally vulnerable Android application designed to practice identifying, exploiting, and analyzing mobile application security weaknesses aligned with **OWASP Mobile Top 10:2024**.

It simulates a digital video game store where customers can browse games, purchase fictional activation keys, view their orders, and manage a personal game library.

> **Warning:** This application contains intentional security vulnerabilities. Run it only in controlled, isolated lab environments. Do not expose the backend to the Internet or use real credentials, payment information, or activation keys.

---

## Requirements

**Kali Linux** is recommended for hosting the lab backend. An Android emulator or test device is required to run the app.

- Kali Linux with Docker Engine and Docker Compose v2
- Android Studio and an Android emulator or test device
- Network connectivity between Android and Kali Linux
- ADB and JADX for mobile security exercises

Install Docker on Kali Linux:

```bash
sudo apt update
sudo apt install -y docker.io docker-compose
sudo systemctl enable docker --now
```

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

### 4. Install the Android app

Open the repository's `android/` directory as a project in **Android Studio**, sync Gradle, and run the `app` configuration on an Android emulator or test device.

SIMA Store is an **Android application**, not a web storefront. The Docker container runs its API; the mobile app runs separately on Android.

---

## How to Access the Lab

From the Kali machine running Docker:

| Component | Address |
| --- | --- |
| Backend API | http://127.0.0.1:8100 |
| Swagger API Documentation | http://127.0.0.1:8100/api/docs |

On Android, open **Lab**, enter the Kali host's reachable **IP address and port 8100**, and select **Connect**.

Find Kali's IPv4 address using:

```bash
ip -4 addr
```

For example, if the Kali host is `192.168.1.122`, configure the Android app with `192.168.1.122:8100`.

**Do not use `localhost` on Android:** it refers to the Android device, not the Kali host.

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
