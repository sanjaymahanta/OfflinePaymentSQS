# End-to-End Offline-to-Online Payment Recovery & AWS SQS Verification

An end-to-end test automation framework demonstrating how to validate **fintech payment resilience** across the UI, browser network layer, and AWS cloud messaging infrastructure.

## Why This Matters
Standard UI tests only cover happy-path scenarios with stable internet. In production payment flows, temporary network drops can cause UI crashes, lost transactions, or duplicate payment events during retries. This project automates chaos network simulation and verifies backend queue idempotency in a single test run.

## Architecture & Test Flow
1. **UI Action & Network Drop (CDP):** Launches the checkout page in Chrome, uses Chrome DevTools Protocol (`Network.emulateNetworkConditions`) to simulate an immediate offline state upon clicking **Pay**, and verifies the UI enters a graceful `"Network lost... Retrying"` state.
2. **Network Restoration & Recovery:** Re-enables network connectivity after 3 seconds and asserts that the transaction auto-recovers to `"Payment Success"` with a unique `TXN_ID`.
3. **AWS SQS Event Verification:** Uses the **AWS SDK for Java v2 (`SqsClient`)** to publish/poll messages in `ap-south-1` and asserts that **exact 1 event** exists for the recovered `TXN_ID` (preventing duplicate charges or silent drops), followed by message cleanup.

## Tech Stack
- **Language:** Java 17+
- **UI & Network Simulation:** Selenium WebDriver, Chrome DevTools Protocol (CDP)
- **Test Runner & Assertions:** TestNG
- **Cloud Messaging:** AWS SQS (AWS SDK for Java v2)

## Prerequisites
- Java 17+ and Maven
- Google Chrome
- AWS Account with an SQS Standard Queue (`payment-events-queue`)
- AWS CLI configured locally (`aws configure` with IAM credentials and region `ap-south-1`)

## Setup & Execution
1. Clone the repository:
   ```bash
   git clone https://github.com/sanjaymahanta/OfflinePaymentSQS.git