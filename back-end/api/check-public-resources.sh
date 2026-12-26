#!/usr/bin/env bash
# À lancer depuis le PC client. Aucun secret ni fichier .env nécessaire.
# Usage : bash check-public-resources.sh [http(s)://domaine[:port]]
# Codes de sortie : 0 = réponses attendues, 1 = échec, 2 = accès à confirmer.
set -u

if [[ ${1:-} == --help || ${1:-} == -h ]]; then
    head -n 4 "$0"
    exit 0
fi
base=${1:-http://apidev.jalle-astro.fr}
base=${base%/}
if [[ $# -gt 1 || ! $base =~ ^https?://[^/\?\#[:space:]]+$ ]]; then
    echo "Usage : bash $0 [http(s)://domaine[:port]]" >&2
    exit 1
fi
command -v curl >/dev/null 2>&1 || { echo "Installe curl pour utiliser ce script." >&2; exit 1; }
tmp=$(mktemp -d) || exit 1
trap 'rm -rf "$tmp"' EXIT
result=0

echo "Vérification depuis ce PC vers $base"
echo "Requêtes GET uniquement ; aucun corps de réponse affiché."
echo ""

check() {
    local path=$1 protected=$2 meta rc status content_type location
    echo "GET $base$path"
    meta=$(curl --silent --show-error --connect-timeout 5 --max-time 20 \
        --proto '=http,https' --header 'Accept: application/json' \
        --dump-header "$tmp/headers" --output /dev/null \
        --write-out '%{http_code} %{content_type}' \
        "$base$path" 2>"$tmp/error")
    rc=$?
    if [[ $rc -ne 0 ]]; then
        case $rc in
            5|6) echo "  ÉCHEC : résolution DNS impossible." ;;
            7) echo "  ÉCHEC : connexion refusée ou serveur inaccessible (port/pare-feu/Apache)." ;;
            28) echo "  ÉCHEC : délai dépassé." ;;
            35|60) echo "  ÉCHEC : connexion TLS ou certificat invalide." ;;
            *) echo "  ÉCHEC : curl, code $rc." ;;
        esac
        cat "$tmp/error"
        result=1
        echo ""
        return
    fi
    status=${meta%% *}
    content_type=${meta#* }
    case $status in
        2??)
            if [[ $content_type == application/json* || $content_type == application/*+json* ]]; then
                echo "  OK : HTTP $status, réponse JSON."
            else
                echo "  À CONFIRMER : HTTP $status ($content_type), réponse API JSON attendue."
                [[ $result -eq 0 ]] && result=2
            fi
            ;;
        401|403)
            if [[ $protected == yes ]]; then
                echo "  ACCESSIBLE : HTTP $status, authentification/droits requis."
                echo "  Réponse attendue sans jeton ; un contrôle Apache peut aussi la produire."
                [[ $result -eq 0 ]] && result=2
            else
                echo "  ÉCHEC : HTTP $status sur la clé publique normalement accessible."
                result=1
            fi
            ;;
        3??)
            location=$(awk 'tolower($1)=="location:" {$1=""; sub(/^ /, ""); sub(/\r$/, ""); print}' "$tmp/headers")
            echo "  REDIRECTION : HTTP $status vers ${location:-destination inconnue}."
            echo "  Relance avec l'URL de base de destination (par exemple https://apidev.jalle-astro.fr)."
            [[ $result -eq 0 ]] && result=2
            ;;
        404) echo "  ÉCHEC : HTTP 404, vérifier le VirtualHost, le ProxyPass et le chemin Spring."; result=1 ;;
        502|503|504) echo "  ÉCHEC : HTTP $status, vérifier les services Java et les ports 8081–8084."; result=1 ;;
        *) echo "  ÉCHEC : HTTP $status, consulter les journaux Apache et Java."; result=1 ;;
    esac
    echo ""
}

check /authorization-server/oauth/token_key no
check /resource-adherents/adherent/liste yes
check /resource-authorization/authentification/0 yes
check /resource-utilitaire/saison/liste yes

case $result in
    0) echo "Les quatre points d'entrée renvoient une réponse JSON avec succès." ;;
    1) echo "Au moins un contrôle a échoué." ;;
    2) echo "Accès à confirmer : redirection, réponse inattendue ou accès protégé."
       echo "Un 401/403 indique une réponse HTTP, sans prouver seul que le bon service Java répond." ;;
esac
echo "Ce contrôle ne valide pas les opérations métier ni les règles CORS du navigateur."
exit "$result"
