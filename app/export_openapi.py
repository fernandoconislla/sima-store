"""Export or verify both OpenAPI snapshots served by SIMA Store."""

import argparse
import json
from pathlib import Path

from app.license_validator import create_license_validator_app
from app.main import create_app


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--check", action="store_true",
                        help="Fail if either OpenAPI snapshot differs from FastAPI")
    args = parser.parse_args()
    schemas = {
        Path("docs/openapi.json"): create_app().openapi(),
        Path("docs/license_validator_openapi.json"):
            create_license_validator_app(db_path=":memory:").openapi(),
    }
    for output, schema in schemas.items():
        rendered = json.dumps(schema, ensure_ascii=False, indent=2) + "\n"
        if args.check:
            if not output.is_file() or output.read_text(encoding="utf-8") != rendered:
                raise SystemExit(f"Outdated OpenAPI: run python -m app.export_openapi ({output})")
            print(f"Swagger/OpenAPI synchronized: {output}")
        else:
            output.parent.mkdir(parents=True, exist_ok=True)
            output.write_text(rendered, encoding="utf-8")
            print(f"Updated: {output}")


if __name__ == "__main__":
    main()
