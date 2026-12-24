"""Unit and API tests for GitHub Releases in-app update checking and safety guards."""

from __future__ import annotations

import httpx
import pytest
from fastapi.testclient import TestClient

from app.config import APP_VERSION
from app.main import create_app
from app.update_engine import (
    extract_sha256_for_asset,
    is_allowed_update_url,
    is_newer_version,
    parse_version_tuple,
)


def test_version_parsing_and_comparison() -> None:
    assert parse_version_tuple("v1.10.2") == (1, 10, 2)
    assert is_newer_version("v1.10.0", "1.2.1") is True
    assert is_newer_version("1.3.0", "1.2.9") is True
    assert is_newer_version("v1.3.0", "1.3.0") is False
    assert is_newer_version("1.2.1", "1.3.0") is False


def test_allowed_update_url_hosts() -> None:
    assert is_allowed_update_url("https://api.github.com/repos/Mansoor9635/tubeforge-studio/releases/latest") is True
    assert is_allowed_update_url("https://github.com/Mansoor9635/tubeforge-studio/releases/download/v1.3.0/TubeForgeStudioSetup.exe") is True
    assert is_allowed_update_url("https://objects.githubusercontent.com/some/asset") is True
    assert is_allowed_update_url("https://release-assets.githubusercontent.com/some/asset") is True
    assert is_allowed_update_url("http://github.com/Mansoor9635/tubeforge-studio/releases/latest") is False
    assert is_allowed_update_url("https://evil.example.com/TubeForgeStudioSetup.exe") is False


def test_extract_sha256_digest_and_body_fallback() -> None:
    digest_hex = "a" * 64
    assert extract_sha256_for_asset({"digest": f"sha256:{digest_hex}"}, "", "TubeForgeStudioSetup.exe") == digest_hex

    body_hex = "b" * 64
    body = f"- **Windows Installer:** `TubeForgeStudioSetup.exe`\n  - SHA-256: `{body_hex}`\n"
    assert extract_sha256_for_asset({}, body, "TubeForgeStudioSetup.exe") == body_hex
    assert extract_sha256_for_asset({}, "no checksum here", "TubeForgeStudioSetup.exe") is None


@pytest.fixture()
def client(tmp_path, monkeypatch: pytest.MonkeyPatch):
    monkeypatch.setenv("YTMS_DATA_DIR", str(tmp_path / "studio_data"))
    app = create_app()
    with TestClient(app) as tc:
        yield tc


def test_update_endpoints_mocked(client: TestClient, monkeypatch: pytest.MonkeyPatch) -> None:
    health = client.get("/api/health")
    assert health.status_code == 200
    assert health.json()["app_version"] == APP_VERSION
    assert health.json()["is_desktop"] is False

    sha = "c" * 64
    fake_release = {
        "tag_name": "v9.9.9",
        "name": "TubeForge Studio v9.9.9",
        "html_url": "https://github.com/Mansoor9635/tubeforge-studio/releases/tag/v9.9.9",
        "body": f"Windows: TubeForgeStudioSetup.exe SHA-256: {sha}",
        "assets": [
            {
                "name": "TubeForgeStudioSetup.exe",
                "size": 61000000,
                "digest": f"sha256:{sha}",
                "browser_download_url": "https://github.com/Mansoor9635/tubeforge-studio/releases/download/v9.9.9/TubeForgeStudioSetup.exe",
            },
            {
                "name": "TubeForgeStudio-v9.9.9.apk",
                "size": 170000000,
                "browser_download_url": "https://github.com/Mansoor9635/tubeforge-studio/releases/download/v9.9.9/TubeForgeStudio-v9.9.9.apk",
            },
        ],
    }

    class FakeClient:
        def __init__(self, **_kwargs):
            pass

        def __enter__(self):
            return self

        def __exit__(self, *_args):
            return False

        def get(self, url: str):
            return httpx.Response(200, json=fake_release)

    import app.update_engine as upd_mod

    monkeypatch.setattr(upd_mod.httpx, "Client", FakeClient)

    res = client.get("/api/update/check")
    assert res.status_code == 200
    data = res.json()
    assert data["update_available"] is True
    assert data["latest_version"] == "9.9.9"
    assert data["asset_name"] == "TubeForgeStudioSetup.exe"
    assert data["asset_sha256"] == sha
    assert data["can_auto_install"] is False

    # Non-frozen test environment refuses auto-executing installer
    install = client.post("/api/update/install")
    assert install.status_code == 400

    # When already on latest version, install returns 409
    fake_release["tag_name"] = f"v{APP_VERSION}"
    up_to_date = client.get("/api/update/check")
    assert up_to_date.status_code == 200
    assert up_to_date.json()["update_available"] is False
    assert client.post("/api/update/install").status_code == 409
