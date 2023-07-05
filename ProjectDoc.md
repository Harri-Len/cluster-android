# Cluster Agency Banking Android App

This is an Android app that serves as an agency banking platform, 
allowing agents to perform various financial transactions and account-related activities.

## Features

- User Authentication: Agents can sign in or sign up for an account.
- Financial Transactions: Agents can perform card transactions, card transfers, deposits, pay bills, do airtime top-up, and send funds on behalf of customers.
- Agents can generate reports for all the different transactions we support. This information is added to their profile.
- Customer Account Management: Agents can open new customer accounts and check customer account balances.

## Technology Stack

- Kotlin
- MVVM architecture
- Jetpack Compose for UI
- XML layouts for legacy UI components
- Room for local database
- Retrofit for network calls
- Koin for dependency injection
- SharedPreferences for caching/local storage
- Extension classes like dialog provider etc for reusablity

## Terminals We Support
- dspread
- horizonpay
- nexgo
- wizar
- telpo

## Modules

- `app`: Main application module, depends on all other modules.
- `core`: Data layer containing data sources, and database.
- `uicentral`: UI layer with Jetpack Compose UI components.
- `pos` : Entry point for card transaction specific features
- `poscore` : Data holder for the pos module
- Modules for the different terminals : `telpo`, `dspread`, `horizonpay`, `nexgo`, `wizar`

## Getting Started

1. Clone the repository: `git clone https://yourUsername@bitbucket.org/appzonegroup/creditclub.consolidated.polarismobile.git`
2. Open the project in Android Studio in any latest version.
3. Build and run the app on an Android device or emulator.

## Libraries/API used in the project
- Room 
