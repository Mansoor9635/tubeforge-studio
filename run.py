"""Convenience entry point to launch TubeForge Studio locally and on Railway."""

from __future__ import annotations

import os
import uvicorn


def main() -> None:
    host = os.environ.get("YTMS_HOST", "127.0.0.1")
    # Railway injects PORT; YTMS_PORT takes priority for local overrides.
    port = int(os.environ.get("YTMS_PORT") or os.environ.get("PORT") or "8000")
    uvicorn.run("app.main:app", host=host, port=port, reload=False)


if __name__ == "__main__":
    main()
