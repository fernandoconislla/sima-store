"""Export or check the single OpenAPI contract for all nine SIMA Store endpoints."""

import argparse
import json
from pathlib import Path

from app.main import create_app


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--check", action="store_true",
                        help="Fail if the unified OpenAPI snapshot differs from FastAPI")
    args = parser.parse_args()
    output = Path("docs/openapi.json")
    rendered = json.dumps(create_app().openapi(), ensure_ascii=False, indent=2) + "\n"
    if args.check:
        if not output.is_file() or json.loads(output.read_text(encoding="utf-8")) != json.loads(rendered):
            raise SystemExit(f"Outdated OpenAPI: run python -m app.export_openapi ({output})")
        print(f"Swagger/OpenAPI synchronized: {output}")
    else:
        output.parent.mkdir(parents=True, exist_ok=True)
        output.write_text(rendered, encoding="utf-8")
        print(f"Updated: {output}")


if __name__ == "__main__":
    main()
