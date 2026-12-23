# QA environment and evidence

Use only disposable QA data and a dedicated local network. Never point this project at a production or shared store. The Java runner restricts storefront and SQL hosts. Data-changing suites also require the isolated database identity in a local ignored file or in the agent environment. This check guards against accidental targeting. It does not replace SQL permissions.

## Credential history

An earlier Jenkins job token and SQL password were removed from tracked configuration. Treat the historical values as exposed. The Jenkins and database owners should confirm revocation or rotation and record the date privately. Reset any reused credentials in the systems where they were used. Do not paste values into reports or logs. The repository cannot prove external rotation. Use environment bindings, never command-line secrets.

## Seed and access

The legacy SQL backup contains an installed store. A checksum validates the artifact identity only. Before redistribution restore into an offline disposable instance, review customer and address data, plugin secrets, outbound mail queues, tokens and account hashes, and regenerate using synthetic data if needed. Record reviewer and seed version. Keep external mail and payment providers disabled. Use dedicated test logins. Reserve the built-in administrator for disposable bootstrap where possible. Grant the runner only QA read, test-row cleanup and stock compensation privileges, with access to the database identity view.

## Diagnostics

Failure screenshots, traces, videos and Allure attachments can contain form values and session state. Keep them private. Authenticated hosted jobs disable visual attachments and use five-day retention. Inspect any archived artifact before sharing. Do not publish a raw environment dump or rendered Compose configuration. The project ignores local credentials, the database identity and test scratch files.
