#!/bin/bash
echo "Démarrage de genJKS.sh"
set -euo pipefail
trap 'echo "Échec de genJKS.sh à la ligne $LINENO (code $?)." >&2' ERR
umask 077

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"

echo "Répertoire de sortie : $SCRIPT_DIR"
for tool in keytool openssl; do
    if ! command -v "$tool" >/dev/null; then
        echo "Erreur : $tool introuvable dans le PATH." >&2
        exit 1
    fi
done

# Ne remplacer les fichiers existants qu'apres generation et validation.
WORK_DIR="$(mktemp -d "$SCRIPT_DIR/.keygen.XXXXXX")"
trap 'rm -rf -- "$WORK_DIR"' EXIT

# Generation interactive de l'identite du certificat, comme auparavant.
echo "Génération RSA. Répondez aux questions de keytool dans la console."
keytool -genkeypair -alias privatekey -keyalg RSA -validity 1825 \
    -keypass mypass -storepass mypass -keystore "$WORK_DIR/privatekey.jks"

# Le mot de passe explicite evite toute invite pendant l'export.
echo "Export du certificat et de la clé publique..."
keytool -exportcert -rfc -alias privatekey \
    -keystore "$WORK_DIR/privatekey.jks" -storepass mypass \
    -file "$WORK_DIR/certificate.pem"
openssl x509 -in "$WORK_DIR/certificate.pem" -pubkey -noout \
    > "$WORK_DIR/publickey.txt"

# Spring Security attend une cle publique X.509 au format PEM.
echo "Validation de la clé publique..."
openssl pkey -pubin -in "$WORK_DIR/publickey.txt" -noout
if [[ "$(head -n 1 "$WORK_DIR/publickey.txt")" != '-----BEGIN PUBLIC KEY-----' ]]; then
    echo 'Format PEM de la cle publique invalide.' >&2
    exit 1
fi

echo "Enregistrement de privatekey.jks et publickey.txt..."
mv -f "$WORK_DIR/privatekey.jks" "$SCRIPT_DIR/privatekey.jks"
mv -f "$WORK_DIR/publickey.txt" "$SCRIPT_DIR/publickey.txt"
echo "Keystore et cle publique PEM generes dans $SCRIPT_DIR."
