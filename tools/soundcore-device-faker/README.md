# Soundcore device simulator

This optional OpenSCQ30 development tool uses [Bumble](https://github.com/google/bumble) and TOML fixtures to simulate a device on a dedicated test adapter. OwlSwitch runs independently of this tool.

## Local setup

Use Python 3.11 or later with a virtual environment and a [compatible Bluetooth transport](https://google.github.io/bumble/transports/index.html). Install the dependencies in [pyproject.toml](pyproject.toml). The entry point takes a transport and a fixture such as [a3004.toml](devices/a3004.toml). Restart after changing the name or RFCOMM UUID.

## Remote setup

Copy `.env.example` to `.env` and specify the test host, user and transport. Check the [justfile](justfile) before syncing. The sync task deletes files absent from the source in the remote project directory. Use a dedicated test directory.

Run `just init-remote` to synchronize and install dependencies, then `just run-remote a3004` to select the example fixture. The optional `just sync-remote-watch` task watches for local changes.
