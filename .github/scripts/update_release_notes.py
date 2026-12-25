#!/usr/bin/env python3
"""Refresh release titles and descriptions for existing Void Laucher tags."""
import json
import os
import urllib.error
import urllib.request

repository = os.environ["GITHUB_REPOSITORY"]
token = os.environ["GITHUB_TOKEN"]
api = f"https://api.github.com/repos/{repository}/releases?per_page=100"

request = urllib.request.Request(
    api,
    headers={
        "Accept": "application/vnd.github+json",
        "Authorization": f"Bearer {token}",
        "X-GitHub-Api-Version": "2022-11-28",
    },
)
with urllib.request.urlopen(request, timeout=30) as response:
    releases = json.load(response)

versions = {
    "void-build-368-1": "1.3.5",
    "void-build-361-1": "1.3.0",
    "void-build-345-1": "1.2.5",
    "void-build-336-1": "1.2.0",
    "void-build-331-1": "1.1.5",
    "void-build-286-1": "1.1.0",
    "void-build-250-1": "1.0.0",
}

for release in releases:
    tag = release["tag_name"]
    if tag in versions:
        version = versions[tag]
        title = f"Void Laucher {version}"
        body = (
            f"## Void Laucher {version}\n\n"
            "Versão publicada do launcher Android para Minecraft: Java Edition.\n\n"
            "**Download:** use o APK anexado a esta publicação.\n\n"
            "**Compatibilidade:** depende do dispositivo, da versão do Android, "
            "da versão do Minecraft e dos componentes selecionados.\n\n"
            "Consulte o README do repositório para instruções de instalação e "
            "relato de problemas. Esta descrição não substitui um changelog "
            "detalhado das alterações específicas desta versão."
        )
        prerelease = False
    elif tag.startswith("void-build-"):
        build = tag.removeprefix("void-build-")
        title = f"Void Laucher • Build {build}"
        body = (
            "## Build de desenvolvimento\n\n"
            "Compilação automatizada para testes da branch principal "
            "`void-launcher`. Pode conter falhas e não deve ser tratada como "
            "uma versão estável.\n\n"
            "**APK:** arquivo anexado a esta publicação.\n"
            "**Relatos:** abra uma Issue com dispositivo, Android, versão do "
            "Minecraft e passos para reproduzir."
        )
        prerelease = True
    else:
        continue

    if release.get("name") == title and release.get("body") == body and release.get("prerelease") == prerelease:
        continue

    patch_url = f"https://api.github.com/repos/{repository}/releases/{release['id']}"
    payload = json.dumps({
        "name": title,
        "body": body,
        "prerelease": prerelease,
    }).encode()
    patch = urllib.request.Request(
        patch_url,
        data=payload,
        method="PATCH",
        headers={
            "Accept": "application/vnd.github+json",
            "Authorization": f"Bearer {token}",
            "X-GitHub-Api-Version": "2022-11-28",
            "Content-Type": "application/json",
        },
    )
    try:
        with urllib.request.urlopen(patch, timeout=30) as response:
            print(f"Updated {tag}: {title} ({response.status})")
    except urllib.error.HTTPError as error:
        details = error.read().decode("utf-8", "replace")
        raise SystemExit(f"Could not update {tag}: HTTP {error.code}: {details}")
