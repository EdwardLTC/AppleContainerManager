# Changelog

## Unreleased

## 0.2.3

### Changed

- Run console tabs now remain open after the process completes.

## 0.2.2

### Added

- Added a configurable Dockerfile build dialog with build arguments, target, cache and pull options, platform, resource
  limits, labels, and extra CLI arguments.

### Changed

- Streamed command output now supports ANSI colors in the Run console, and completed process tabs close automatically.

### Fixed

- Fixed duplicate Dockerfile gutter markers.
- Dockerfile builds without an image tag now still start and open the Run console.

## 0.2.1

### Fixed

- Fixed Compose startup failures caused by single-label network aliases by qualifying service and hostname aliases with
  the project DNS domain.

## 0.2.0

### Added

- Added **Clean** button in the Containers toolbar to reclaim unused space on running containers (`container clean`).
- Added **Kernel arguments** (`--kernel-arg`) input and network DNS alias syntax hint to the Run Configuration editor.
- Added **Update to Latest** in the System tab to check for newer Apple `container` releases and run
  `update-container.sh` with administrator privileges.
- Added table clipboard copy (`Cmd+C` / `Ctrl+C`, **Copy Cell**, **Copy Row**) and right-click context menus across
  Containers, Images, Volumes, and Networks tabs.
- Added **Copy Connection String** in the Containers context menu for running containers.
- Added **Clusters** support with tab (`container cluster`) with cluster creation dialog (`--name`, `--node-image`,
  `--cpus`, `--memory`, `--workers`, `--cni`, `--shared-image-store`, `--rm`), `Write Kubeconfig`, `Inspect`, and
  `Delete`.
- Added **Container Registry** login, logout, and logged-in registry listing in **Settings → Tools → Apple Container
  Manager**.
- Replaced the plain `Pull Image` input prompt with an interactive **Pull Image from Registry** browser dialog
  supporting Docker Hub search, tag selection, and optional platform override.
- Updated Compose gutter icons (`services:` run/down all, per-service run with dependencies), added `container_name`/
  `hostname` support, and attached network DNS aliases (`--network ...,alias=...`).

### Changed

- Updated CLI command wrappers and [Command Reference.md](Command%20Reference.md) for Apple `container` v1.7.1:
    - Added `container commit` and `container clean` in `ContainerCommands`.
    - Replaced deprecated `container k8s` commands (`K8sCommands`) with `container cluster` (`ClusterCommands`:
      `create`, `delete`, `list`, `write-config`).
    - Added `--kernel-arg` support to `RunSpec` / `ArgBuilders` (`container run` / `container create`).
    - Added user (`--user`, `--uid`, `--gid`, `--home`) and resource/VM options to `MachineCommands.create`.

### Fixed

- Fixed **View Live Stats** rendering raw VT100 escape sequences and flickering on refresh by switching to a
  flicker-free, in-place live stats panel polling `container stats --no-stream`.

## 0.1.4

### Changed

- Replaced the deprecated `FileEditorManager.openFile(file, focusEditor)` call in the JSON preview with
  `OpenFileDescriptor`, removing the deprecated API usage reported by the Plugin Verifier.

## 0.1.3

### Changed

- Reworked Compose Up with project-scoped networks and volumes, `.env` interpolation, dependency ordering, safe
  reconciliation, and rollback on partial failure.
- Compose projects now use labels and configuration fingerprints to preserve unchanged running services and recreate
  changed services safely.
- Added Apple Container DNS-domain detection with actionable guidance when service-name discovery has not been
  configured.

### Fixed

- Table container isn’t present in the list

## 0.1.2

### Changed

- Replaced Containers, Images, Networks, and Volumes IDE action toolbars with native controls that update immediately
  with selection and runtime state.
- Grouped tool-window panel and toolbar sources by tab, and extracted shared toolbar execution, loading, and JSON
  preview components.
- Removed obsolete action registrations and implementations are now replaced by native toolbars.
- Optimize parseExposedPorts

## 0.1.1

### Changed

- WorkingDir now will be free text input instead of a picker.

## 0.1.0

### Breaking Changes

- Move ToolWindow into `Service Contributor`

## 0.0.3

### Fix

- Runline marker on Dockerfile are not executed properly.

## 0.0.2

### Added

- Add support for parsing `EXPOSE [port/protocol]` patterns.
- Add support for parsing `EXPOSE map [port/protocol]` patterns.
- Support build from `dockerfile`

### Fixed

- Duplicate Run line marker on Dockerfile

## 0.0.1

### Added

- Initial release.
