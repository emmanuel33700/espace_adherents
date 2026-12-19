#!/usr/bin/env bash
set -euo pipefail
umask 077

# Ce script peut être installé directement dans /home/webuser/application.
SOURCE_DIR="${SOURCE_DIR:-/home/webuser/workspace/espace_adherents/back-end/api}"
APP_DIR="${APP_DIR:-/home/webuser/application}"
MODULES=(authorization-server resource-adherents resource-authorization resource-utilitaire)
BUILD=false
BRANCH=""
ACTION=start

usage() {
    cat <<'HELP'
Usage : ./start-resources-dev.sh [--build [--branch NOM]] | stop

Copie les JAR déjà générés depuis les sources,
puis lance les quatre services en arrière-plan avec le profil dev.
Le fichier APP_DIR/.env doit exister et reste inchangé.
Les services continuent après la fermeture du terminal.
Le statut de démarrage est vérifié dans les logs pendant 60 secondes maximum.
Les requêtes HTTP sont journalisées dans APP_DIR/logs/access/.
Le fichier APP_DIR/logback.xml remplace la configuration embarquée.
Un logback.xml à la racine des sources est copié dans APP_DIR.
Les PID sont enregistrés dans APP_DIR/pids/<service>.pid.
  --build      Faire un git pull --ff-only, puis compiler avec Maven (tests non exécutés).
  --branch NOM Sélectionner la branche à compiler avec --build (branche courante par défaut).
  stop, --stop Arrêter les services (attente maximale : 30 secondes).
  -h, --help   Afficher cette aide.

Variables facultatives : SOURCE_DIR, APP_DIR, JAVA_HOME, MVN,
SPRING_PROFILES_ACTIVE (dev par défaut).
Les chemins JKS_KEYSTORE et KEY_PUBLIC du .env doivent désigner les clés
déjà présentes dans APP_DIR si les chemins sont relatifs.
PostgreSQL doit être démarré séparément.
HELP
}

while (( $# )); do
    arg="$1"
    shift
    case "$arg" in
        --build) BUILD=true ;;
        --branch)
            if [[ -n "$BRANCH" || -z "${1:-}" || "$1" == -* ]] ||
               ! git check-ref-format "refs/heads/$1" >/dev/null; then
                echo 'Indiquer un seul nom de branche valide après --branch.' >&2
                exit 2
            fi
            BRANCH="$1"
            shift
            ;;
        stop|--stop) ACTION=stop ;;
        -h|--help) usage; exit 0 ;;
        *) echo "Argument inconnu : $arg" >&2; usage >&2; exit 2 ;;
    esac
done

if [[ -n "$BRANCH" ]] && ! $BUILD; then
    echo "L’option --branch nécessite --build." >&2
    exit 2
fi

[[ "$APP_DIR" = /* ]] || APP_DIR="$PWD/$APP_DIR"
if [[ "$ACTION" = stop ]]; then
    if $BUILD; then
        echo 'Les options stop et --build sont incompatibles.' >&2
        exit 2
    fi
    # Envoyer SIGTERM à tous les services avant d'attendre leur arrêt.
    result=0
    for module in "${MODULES[@]}"; do
        pid_file="$APP_DIR/pids/$module.pid"
        if [[ ! -f "$pid_file" ]]; then
            echo "$module : aucun PID enregistré."
            continue
        fi
        pid="$(cat "$pid_file")"
        if [[ ! "$pid" =~ ^[1-9][0-9]*$ ]]; then
            echo "$module : PID invalide dans $pid_file." >&2
            result=1
            continue
        fi
        if ! kill -0 "$pid" 2>/dev/null; then
            rm -- "$pid_file"
            echo "$module : déjà arrêté."
        elif kill "$pid" 2>/dev/null; then
            echo "$module : arrêt demandé (PID $pid)."
        else
            echo "$module : impossible d'arrêter le PID $pid." >&2
            result=1
        fi
    done
    deadline=$((SECONDS + 30))
    for module in "${MODULES[@]}"; do
        pid_file="$APP_DIR/pids/$module.pid"
        [[ -f "$pid_file" ]] || continue
        pid="$(cat "$pid_file")"
        [[ "$pid" =~ ^[1-9][0-9]*$ ]] || continue
        while kill -0 "$pid" 2>/dev/null && (( SECONDS < deadline )); do
            sleep 1
        done
        if kill -0 "$pid" 2>/dev/null; then
            echo "$module : PID $pid toujours actif ; fichier PID conservé." >&2
            result=1
        else
            rm -- "$pid_file"
            echo "$module : arrêté."
        fi
    done
    exit "$result"
fi

SOURCE_DIR="$(cd -- "$SOURCE_DIR" && pwd -P)"
JAVA_BIN="${JAVA_HOME:+$JAVA_HOME/bin/}java"
command -v "$JAVA_BIN" >/dev/null 2>&1 || {
    echo 'Java introuvable. Configurer JAVA_HOME vers un JDK 21 ou supérieur.' >&2
    exit 1
}
# Un chemin absolu reste valide après le changement de répertoire.
JAVA_BIN="$(command -v "$JAVA_BIN")"
[[ "$JAVA_BIN" = /* ]] || JAVA_BIN="$PWD/$JAVA_BIN"

if [[ ! -f "$APP_DIR/.env" || ! -r "$APP_DIR/.env" ]]; then
    echo "Configuration absente ou illisible : $APP_DIR/.env" >&2
    exit 1
fi

if $BUILD; then
    if [[ -n "$BRANCH" ]]; then
        if ! git -C "$SOURCE_DIR" show-ref --verify --quiet "refs/heads/$BRANCH"; then
            git -C "$SOURCE_DIR" fetch origin "refs/heads/$BRANCH:refs/remotes/origin/$BRANCH"
        fi
        git -C "$SOURCE_DIR" switch "$BRANCH"
    fi
    current_branch="$(git -C "$SOURCE_DIR" symbolic-ref --quiet --short HEAD)" || {
        echo 'Aucune branche active. Utiliser --build --branch NOM.' >&2
        exit 1
    }
    git -C "$SOURCE_DIR" pull --ff-only
    echo '========================================'
    echo 'Préparation du déploiement'
    echo '========================================'
    printf 'Branche Git : %s\n' "$current_branch"
    git -C "$SOURCE_DIR" log -1 --format='Commit      : %h%nMessage     : %s'
    echo '========================================'
    (cd "$SOURCE_DIR" && "${MVN:-mvn}" -B \
        -pl authorization-server,resource-adherents,resource-authorization,resource-utilitaire \
        -am -DskipTests clean package)
fi

# Vérifier les fichiers avant de modifier la destination.
LOGGING_ARGS=()
for module in "${MODULES[@]}"; do
    [[ -f "$SOURCE_DIR/$module/target/$module.jar" ]] || {
        echo "JAR absent : $SOURCE_DIR/$module/target/$module.jar — utiliser --build." >&2
        exit 1
    }
done

mkdir -p "$APP_DIR"
APP_DIR="$(cd -- "$APP_DIR" && pwd -P)"
[[ "$APP_DIR" != "$SOURCE_DIR" ]] || { echo 'La destination doit différer des sources.' >&2; exit 1; }
# Refuser une nouvelle copie si une instance suivie tourne déjà.
for module in "${MODULES[@]}"; do
    pid_file="$APP_DIR/pids/$module.pid"
    if [[ -f "$pid_file" ]]; then
        pid="$(cat "$pid_file")"
        if [[ "$pid" =~ ^[1-9][0-9]*$ ]] && kill -0 "$pid" 2>/dev/null; then
            echo "$module est déjà lancé (PID $pid). Arrêter les services avant de relancer." >&2
            exit 1
        fi
    fi
done
if [[ -f "$SOURCE_DIR/logback.xml" ]]; then
    cp -- "$SOURCE_DIR/logback.xml" "$APP_DIR/logback.xml"
    chmod 600 "$APP_DIR/logback.xml"
fi
for module in "${MODULES[@]}"; do
    cp -- "$SOURCE_DIR/$module/target/$module.jar" "$APP_DIR/$module.jar"
done

export ENV_FILE="$APP_DIR/.env"
if [[ -f "$APP_DIR/logback.xml" ]]; then
    LOGGING_ARGS+=("--logging.config=file:$APP_DIR/logback.xml")
fi
LOG_DIR="$APP_DIR/logs"
export APP_LOG_DIR="$LOG_DIR"
mkdir -p "$LOG_DIR/console" "$LOG_DIR/access" "$APP_DIR/pids"
cd -- "$APP_DIR"

for module in "${MODULES[@]}"; do
    nohup "$JAVA_BIN" -jar "$APP_DIR/$module.jar" \
        "--spring.config.import=file:$ENV_FILE[.properties]" \
        "--spring.application.name=$module" \
        "--spring.profiles.active=${SPRING_PROFILES_ACTIVE:-dev}" \
        ${LOGGING_ARGS[@]+"${LOGGING_ARGS[@]}"} \
        "--server.tomcat.accesslog.enabled=true" \
        "--server.tomcat.accesslog.directory=$LOG_DIR/access" \
        "--server.tomcat.accesslog.prefix=$module" \
        "--server.tomcat.accesslog.suffix=.log" \
        "--server.tomcat.accesslog.buffered=false" \
        "--server.tomcat.accesslog.pattern=%t %m %U %s %Dms" \
        "--logging.file.path=$LOG_DIR" < /dev/null > "$LOG_DIR/console/$module.log" 2>&1 &
    pid="$!"
    echo "$pid" > "$APP_DIR/pids/$module.pid"
    echo "$module : démarrage en cours (PID $pid)."
done
echo "Configuration : $ENV_FILE"
echo "PID : $APP_DIR/pids/"

deadline=$((SECONDS + 60))
result=0
for module in "${MODULES[@]}"; do
    pid_file="$APP_DIR/pids/$module.pid"
    pid="$(cat "$pid_file")"
    log_file="$LOG_DIR/console/$module.log"

    while :; do
        if ! kill -0 "$pid" 2>/dev/null; then
            rm -- "$pid_file"
            status="ÉCHEC — le processus s’est arrêté"
            break
        fi
        if grep -Eq 'APPLICATION FAILED TO START|Application run failed' "$log_file"; then
            status="ÉCHEC — erreur de démarrage dans les logs"
            break
        fi
        if grep -Eq 'Started [[:alnum:]_.$]+ in [0-9.,]+ seconds' "$log_file"; then
            echo "$module : DÉMARRÉ (PID $pid) — $log_file"
            continue 2
        fi
        if (( SECONDS >= deadline )); then
            status="EN ATTENTE — démarrage non confirmé après 60 secondes"
            break
        fi
        sleep 1
    done

    echo "$module : $status — $log_file" >&2
    result=1
done
exit "$result"
