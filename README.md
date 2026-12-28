## Screenshots

| Login | Signup | Home |
|---|---|---|
| <img src="screenshots/login.jpeg" width="220"> | <img src="screenshots/signup.jpeg" width="220"> | <img src="screenshots/home.jpeg" width="220"> |

| Pay | History | Profile |
|---|---|---|
| <img src="screenshots/Pay.jpeg" width="220"> | <img src="screenshots/history.jpeg" width="220"> | <img src="screenshots/profile.jpeg" width="220"> |

| Theme |
|---|
| <img src="screenshots/theme2.jpeg" width="220"> |
## Demo


https://github.com/user-attachments/assets/8f5f090e-59df-458d-a842-bea72c29af1d

# ZarPay
A simulated P2P payment app with bcrypt-hashed MPIN and real-time transaction history.

> Simulated payment app. No real money, not registered with NPCI.

## Features
- **Real-time P2P payments:** send money between users (simulated)
- **Live transaction history:** updates instantly with date, time and success status
- **Secure MPIN:** hashed with bcrypt
- **Brute-force protection:** 3 wrong MPIN attempts lock it for 5 minutes

## Tech Stack
- **Language:** Kotlin
- **UI:** Jetpack Compose
- **Architecture:** MVVM
- **Backend:** Firebase Realtime Database
- **Security:** bcrypt (MPIN hashing)
