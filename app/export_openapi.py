"""Exporta o comprueba el OpenAPI que FastAPI sirve en /api/openapi.json."""
import argparse
import json
from pathlib import Path

from app.main import create_app


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--check', action='store_true', help='Falla si docs/openapi.json no coincide con FastAPI')
    args = parser.parse_args()
    output = Path('docs/openapi.json')
    rendered = json.dumps(create_app().openapi(), ensure_ascii=False, indent=2) + '\n'
    if args.check:
        if not output.is_file() or output.read_text(encoding='utf-8') != rendered:
            raise SystemExit('OpenAPI desactualizado: ejecuta python -m app.export_openapi')
        print('Swagger/OpenAPI sincronizado con los endpoints.')
    else:
        output.parent.mkdir(parents=True, exist_ok=True)
        output.write_text(rendered, encoding='utf-8')
        print(f'Archivo actualizado: {output}')


if __name__ == '__main__':
    main()
