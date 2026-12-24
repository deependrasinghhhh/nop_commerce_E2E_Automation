# Jenkins CI Pipeline

The optional workflow defaults to regression on main. Missing configuration marks the dispatch job skipped on push and fails an explicit manual request. When enabled, the workflow records acceptance and polls the assigned queue item and build until success, cancellation, failure or timeout. A successful connection requires a trusted HTTPS endpoint reachable by the runner. Do not expose an unsecured desktop Jenkins controller to the internet. Main also has an independent GitHub regression job.

## Jenkins prerequisites

- Python 3.11+, Java 21, Maven 3.9+, Docker Compose, and the configured Playwright browser dependencies on the agent.
- Jenkins Pipeline, Git, Credentials Binding, JUnit and AnsiColor plugins. Maven generates the HTML report and history. A missing or failed report fails the build.
- The Jenkins agent container must join the shared Docker bridge `docker_qa-network`. The AUT and SQL Server are then reachable as `http://nopcommerce_web` and `nopcommerce_database:1433`; host-run tests use `http://127.0.0.1:5000` and `127.0.0.1:1433`.

- Set the trusted agent environment variable `QA_DB_ID` to the GUID in the bootstrap-generated `.qa-db-id` from the same deployment. Refresh it after resetting the database. Do not run other builds against that database concurrently.

## Store test credentials in Jenkins

Create these four **Secret text** credentials in the Jenkins Credentials Store. The IDs must match the `withCredentials` bindings in `Jenkinsfile`:

| Credential ID | Value |
|---|---|
| `nop-admin-email` | Admin email for the seeded test store |
| `nop-admin-password` | Admin password for the seeded test store |
| `nop-db-user` | SQL Server login, usually `sa` for the isolated container |
| `nop-db-password` | The same SQL password supplied to the Docker stack |

Do not use a setup script that creates credentials or generates tokens. If the previously checked-in setup script was used, revoke the tokens it created and replace any affected credentials.

## Choose one trigger

For a local controller, the job template polls the tracked main branch every 15 minutes. Existing jobs retain their current configuration. Enable Poll SCM with `H/15 * * * *` in the job if required. A GitHub-hosted runner cannot reach a local loopback controller. Keep inbound access private.

For HTTPS dispatch, disable polling to avoid duplicate runs. Load the updated Jenkinsfile once via a trusted manual main build so Jenkins registers `EXPECTED_SHA`. Manual and polling builds leave that value empty. The dispatcher passes the full GitHub SHA. Jenkins checks git HEAD before binding secrets. After completion the dispatcher independently requires exactly that SCM revision, the expected parameters, and SUCCESS. A newer main checkout fails verification instead of receiving credit for an older commit.

## Configure GitHub-to-Jenkins dispatch

Add these GitHub repository secrets when Jenkins dispatch is desired:

- `JENKINS_URL`: Jenkins base URL, without a trailing slash.
- `JENKINS_USER`: Dedicated Jenkins service account with only the access needed to read and build this job.
- `JENKINS_API_TOKEN`: API token for that service account, stored only in GitHub Secrets.

A push skips the dispatch job when `JENKINS_URL` is absent. If a URL is set but its username or API token is missing, or Jenkins rejects the request, the workflow fails. There is no job-level shared trigger token in the repository. Revoke and replace any token that was previously configured from the checked-in `authToken` value.

## Pipeline reports

Jenkins archives Surefire/TestNG results, Allure output, current-run reports and any enabled failure evidence. Configure the pipeline's `SUITE` parameter to select smoke, API, UI, DB, accessibility, NFR, or full regression coverage. The dispatch workflow passes the selected suite and browser to Jenkins.
