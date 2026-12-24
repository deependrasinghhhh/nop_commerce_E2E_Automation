# QA environment and evidence

Use only disposable QA data and a dedicated local network. Never point this project at a production or shared store. The Java runner restricts storefront and SQL hosts. Data-changing suites also require the isolated database identity in a local ignored file or in the agent environment. This check guards against accidental targeting. It does not replace SQL permissions.

## Credential history

An earlier Jenkins job token and SQL password were removed from tracked configuration. Treat the historical values as exposed. The Jenkins and database owners should confirm revocation or rotation and record the date privately. Reset any reused credentials in the systems where they were used. Do not paste values into reports or logs. The repository cannot prove external rotation. Use environment bindings, never command-line secrets.

## Seed and access

The legacy SQL backup contains an installed store. A checksum validates the artifact identity only. Before redistribution restore into an offline disposable instance, review customer and address data, plugin secrets, outbound mail queues, tokens and account hashes, and regenerate using synthetic data if needed. Record reviewer and seed version. Keep external mail and payment providers disabled. Use dedicated test logins. Reserve the built-in administrator for disposable bootstrap where possible. Grant the runner only QA read, test-row cleanup and stock compensation privileges, with access to the database identity view.

## Diagnostics

Failure screenshots, traces, videos and Allure attachments can contain form values and session state. Keep them private. Authenticated hosted jobs disable visual attachments and use five-day retention. Inspect any archived artifact before sharing. Do not publish a raw environment dump or rendered Compose configuration. The project ignores local credentials, the database identity and test scratch files.

## Offline seed checks

Run `bash scripts/review-seed.sh` from the repository root with Docker and OpenSSL installed. It verifies the digest, starts a temporary SQL Server without networking, restores the backup, prints aggregate review counts and tests mail isolation. The container is removed on exit. Inspect the provenance of flagged data privately before distribution. Counts cannot certify that values are fictional.

Bootstrap disables queued mail and clears SMTP credentials on fresh restores only. Existing installations and the backup remain unchanged. Review existing deployments separately. If a stored credential was ever valid, its owner must revoke it and any reused copies outside this repository. Never upload the restored database, raw messages, addresses or secret values to CI artifacts.
