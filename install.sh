#!/usr/bin/env bash
# 5GPN-Next one-click installer (Go era).
#
# Installs 5GPN-Next on a fresh Linux server with a single command:
#
#   curl -fsSL https://raw.githubusercontent.com/trizomx/5GPN-Next/main/install.sh | sudo bash
#
# Interactive (like 5gpn-next): the script asks for each piece of
# install information on the terminal — domain, certificate email,
# Telegram Bot token and admin IDs (4 questions; a landing-node
# link is env-only via PGW_NODE) — reading from
# /dev/tty so it works even when piped in via `curl | bash` (stdin
# is the script itself). Each question is a block on its own lines
# (step header, explanation, `>` marker), printed on stderr, so
# the prompt text and the typed input never share a line; the token
# is read visibly (echo on) so a typo can be spotted, only the
# per-answer confirmation masks it, and a summary is shown before
# the install starts. Anything
# already set in the environment is used as-is and not asked again.
#
# Unattended (no prompts), pass the values on the sudo command line:
#
#   curl -fsSL https://raw.githubusercontent.com/trizomx/5GPN-Next/main/install.sh \
#     | sudo DOMAIN=dns.example.com EMAIL=admin@example.com bash
#
# Non-interactive (no terminal, or FGPN_NONINTERACTIVE=1): prompts
# are skipped; DOMAIN must be set in the environment or the script
# fails with a clear message.
# Fetch this fork's main branch or a pinned PGW_COMMIT. Build both
# the bootstrap CLI and gateway from the same Git checkout.
set -euo pipefail

REPO="trizomx/5GPN-Next"

SRC_DIR="${PGW_SRC_DIR:-/opt/5gpn-source}"
RUNTIME_DIR="/opt/5gpn"
CONFIG_PATH="$RUNTIME_DIR/etc/5gpn-go.json"

die() {
	printf 'install.sh: error: %s\n' "$*" >&2
	exit 1
}

info() {
	printf 'install.sh: %s\n' "$*"
}

# --- Interactive prompts (block style) -------------------------------------
# Every question is a block on the terminal, never an inline prompt
# printed by the read builtin: a blank line, a step header, the
# question and a short explanation on their own lines, then a `>`
# marker on its own line. The prompt text and the typed input never
# share a line, so on a small phone screen it is always clear where
# you are and what to type. All prompt output goes to stderr (the
# terminal even when piped). Every answer is read visibly (echo on),
# including the Bot token, so a typo can be spotted while typing;
# the per-answer confirmation shows the value as entered, token
# included (the user asked 2026-12-08 that it not be hidden);
# the summary shows it again.

# prompt_block <step> <total> <title> <detail>
#   Prints one question block on the terminal (stderr).
prompt_block() {
	local step="$1" total="$2" title="$3" detail="$4"
	printf '\n[%s/%s] %s\n' "$step" "$total" "$title" >&2
	printf '  %s\n' "$detail" >&2
	printf '>\n' >&2
}

# read_line
#   Reads one line from /dev/tty (plain read, no -p), always with
#   echo on so the typed value is visible. The value is returned in
#   READ_LINE_VALUE, NOT on stdout: reading from /dev/tty inside a
#   command-substitution subshell blocks forever under sudo's
#   use_pty on the GitHub runner (CI #696/#698/#700/#702 — a direct
#   read in the main shell works, a substitution-wrapped read never
#   returns), so callers must call this as a plain statement and
#   read READ_LINE_VALUE, never capture it with $(...).
read_line() {
	local val=""
	read -r val </dev/tty || true
	READ_LINE_VALUE="$val"
}

# confirm_line <title> <value> [empty_note] [silent]
#   Prints the confirmation for one answer (stderr). A secret is
#   shown like any other value unless the caller passes "silent",
#   which prints only "已填写（已隐藏）" instead. An empty optional
#   answer is confirmed explicitly as "未填" so the user sees what
#   was skipped.
confirm_line() {
	local title="$1" value="$2" empty_note="${3:-}" silent="${4:-}"
	if [ -n "$value" ]; then
		if [ "$silent" = "silent" ]; then
			printf '✓ %s：已填写（已隐藏）\n' "$title" >&2
		else
			printf '✓ %s：%s\n' "$title" "$value" >&2
		fi
	elif [ -n "$empty_note" ]; then
		printf '✓ %s：未填（%s）\n' "$title" "$empty_note" >&2
	else
		printf '✓ %s：未填\n' "$title" >&2
	fi
}

# ask_block <step> <total> <var> <title> <detail> [default] [silent] [empty_note]
#   Asks one question as a block and returns the value in
#   ASK_BLOCK_VALUE (not on stdout — same reason as read_line:
#   the interactive read must run in the main shell, never inside
#   a command substitution). Precedence: environment variable >
#   non-interactive default > interactive read from /dev/tty. An
#   environment value is used as-is and only confirmed, never
#   re-asked.
ask_block() {
	local step="$1" total="$2" var="$3" title="$4" detail="$5"
	local default="${6:-}" silent="${7:-}" empty_note="${8:-}" val
	val="${!var:-}"
	if [ -n "$val" ]; then
		confirm_line "$title" "$val" "" "$silent"
		ASK_BLOCK_VALUE="$val"
		return 0
	fi
	if [ "$NONINTERACTIVE" = "1" ]; then
		confirm_line "$title" "$default" "$empty_note" "$silent"
		ASK_BLOCK_VALUE="$default"
		return 0
	fi
	prompt_block "$step" "$total" "$title" "$detail"
	read_line
	val="$READ_LINE_VALUE"
	confirm_line "$title" "${val:-$default}" "$empty_note" "$silent"
	ASK_BLOCK_VALUE="${val:-$default}"
}

# --- Preconditions --------------------------------------------------------
[ "$(id -u)" = "0" ] || die "run as root (e.g. pipe into 'sudo bash')"

case "$(uname -m)" in
	x86_64|amd64) ARCH="amd64" ;;
	aarch64|arm64) ARCH="arm64" ;;
	*) die "unsupported CPU architecture '$(uname -m)'; only amd64 and arm64 are supported" ;;
esac

for tool in git go; do
	command -v "$tool" >/dev/null 2>&1 || die "required tool '$tool' is not installed; install it and retry"
done

# An already-installed server must be upgraded, not re-installed:
# the installer would keep the config, but this script is the
# fresh-install entry point, so refuse rather than guess.
if [ -s "$RUNTIME_DIR/.installed-commit" ] || [ -f "$CONFIG_PATH" ]; then
	die "5GPN-Next is already installed on this server; upgrade it instead: sudo /opt/5gpn/bin/5gpn-ctl --upgrade"
fi

# --- Interactive inputs (5gpn-next style) ---------------------------------
# Non-interactive when FGPN_NONINTERACTIVE=1, or when there is no
# terminal to prompt on (/dev/tty cannot be opened). A piped
# `curl | bash` run still has a terminal, so it stays interactive.
# NOTE: never probe /dev/tty with an exec redirect (opening it on
# a numbered fd in this shell and silencing the error): exec with
# no command applies its redirections to this shell, so that would
# redirect stderr to /dev/null for the rest of the script and
# swallow every prompt. The probe below runs in a subshell, so it
# cannot touch this shell's fds at all.
if [ "${FGPN_NONINTERACTIVE:-0}" = "1" ]; then
	NONINTERACTIVE=1
elif ( exec </dev/tty ) 2>/dev/null; then
	NONINTERACTIVE=0
else
	NONINTERACTIVE=1
fi

# Collect the install inputs, in order. Environment variables win
# over prompts; in non-interactive mode the prompts are skipped and
# only the environment is used. Collected here (reading /dev/tty),
# not in the installer: the installer's stdin is this script when
# piped in, so it could never prompt.
info "5GPN-Next 一键安装：下面逐项问你 4 个安装信息（可留空的项会注明；Ctrl+C 随时退出）"

# DOMAIN is required. Re-prompt until a plausible domain is entered
# (the installer re-validates it against DNS afterwards). A bad
# environment value is cleared so the next round prompts instead
# of returning the same bad value forever. The confirmation is
# printed only once a valid domain is accepted, so an invalid
# entry is never confirmed as if it were good.
while :; do
	if [ -z "${DOMAIN:-}" ]; then
		if [ "$NONINTERACTIVE" = "1" ]; then
			die "DOMAIN is not set; run interactively or re-run with DOMAIN set, e.g.: curl -fsSL https://raw.githubusercontent.com/$REPO/main/install.sh | sudo DOMAIN=dns.example.com bash"
		fi
		prompt_block 1 4 "网关域名" "需已 A 记录指向本机（必填）"
		read_line
		DOMAIN="$READ_LINE_VALUE"
		if [ -z "$DOMAIN" ]; then
			printf '域名不能为空，请重新输入。\n' >&2
			continue
		fi
	fi
	if ! printf '%s' "$DOMAIN" | grep -Eq '^[A-Za-z0-9]([A-Za-z0-9_-]*[A-Za-z0-9])?(\.[A-Za-z0-9]([A-Za-z0-9_-]*[A-Za-z0-9])?)+$'; then
		if [ "$NONINTERACTIVE" = "1" ]; then
			die "DOMAIN '$DOMAIN' 不是有效的完整域名（如 dns.example.com）"
		fi
		printf '无效域名，请输入形如 dns.example.com 的完整域名。\n' >&2
		DOMAIN=""
		continue
	fi
	break
done
# Lowercase, like the installer does.
DOMAIN="$(printf '%s' "$DOMAIN" | tr '[:upper:]' '[:lower:]')"
confirm_line "域名" "$DOMAIN"

# Domain pre-flight (5gpn-next style): it must resolve, and ideally
# to this machine. The installer re-validates it; this is only an
# early warning so a typo fails before the download and build.
# Both network probes are hard-bounded (curl --max-time, `timeout`
# on the resolver) so a slow network can never stall the install:
# on a resolver timeout we cannot tell whether the domain resolves,
# so we warn and continue (the installer re-validates DNS anyway)
# instead of dying. A lookup that completes with no answer still
# dies early — the domain has no A record yet. (CI run #696: the
# unbounded getent hung the pty test for 40s+ on the runner.)
PUBIP="$(curl -fsS --max-time 10 https://api.ipify.org 2>/dev/null || true)"
RESOLVED=""
LOOKUP_TRIED=0
LOOKUP_TIMED_OUT=0
LOOKUP_OUT="$(mktemp)"
if command -v getent >/dev/null 2>&1; then
	LOOKUP_TRIED=1
	if command -v timeout >/dev/null 2>&1; then
		LOOKUP_RC=0
		timeout 10 getent ahostsv4 "$DOMAIN" >"$LOOKUP_OUT" 2>/dev/null || LOOKUP_RC=$?
		if [ "$LOOKUP_RC" = "124" ]; then
			LOOKUP_TIMED_OUT=1
		fi
	else
		getent ahostsv4 "$DOMAIN" >"$LOOKUP_OUT" 2>/dev/null || true
	fi
	RESOLVED="$(awk 'NR==1{print $1}' "$LOOKUP_OUT")"
elif command -v dig >/dev/null 2>&1; then
	LOOKUP_TRIED=1
	if command -v timeout >/dev/null 2>&1; then
		LOOKUP_RC=0
		timeout 10 dig +short A "$DOMAIN" >"$LOOKUP_OUT" 2>/dev/null || LOOKUP_RC=$?
		if [ "$LOOKUP_RC" = "124" ]; then
			LOOKUP_TIMED_OUT=1
		fi
	else
		dig +short A "$DOMAIN" >"$LOOKUP_OUT" 2>/dev/null || true
	fi
	RESOLVED="$(head -1 "$LOOKUP_OUT")"
fi
rm -f "$LOOKUP_OUT"
if [ "$LOOKUP_TIMED_OUT" = "1" ]; then
	info "域名解析预检超时（解析器 10 秒无响应），跳过预检；安装器会再次验证域名解析"
elif [ "$LOOKUP_TRIED" = "1" ] && [ -z "$RESOLVED" ]; then
	die "域名 $DOMAIN 无法解析。请先添加 A 记录指向本机（Cloudflare 须用「仅 DNS / 灰云」）"
elif [ -n "$RESOLVED" ]; then
	if [ -n "$PUBIP" ] && [ "$RESOLVED" != "$PUBIP" ]; then
		if [ "$NONINTERACTIVE" = "1" ]; then
			info "警告：域名解析到 $RESOLVED，与本机公网 IP $PUBIP 不一致（Cloudflare 须关闭橙云代理，证书签发需要）；非交互模式，继续安装（安装器会再次验证域名解析）"
		else
			printf '\n域名解析警告\n' >&2
			printf '  域名 %s 解析到 %s，与本机公网 IP %s 不一致\n' "$DOMAIN" "$RESOLVED" "$PUBIP" >&2
			printf '  （Cloudflare 须关闭橙云代理，证书签发需要）\n' >&2
			printf '  仍要继续？[y/N]\n' >&2
			printf '>\n' >&2
			read -r yn </dev/tty || true
			case "${yn:-N}" in
				y|Y) ;;
				*) die "已取消" ;;
			esac
		fi
	else
		info "域名 $DOMAIN → $RESOLVED"
	fi
else
	info "本机无 getent/dig，跳过域名解析预检；安装器会再次验证"
fi

ask_block 2 4 EMAIL "证书邮箱" "用于接收证书到期提醒（可留空）" "" "" "将用 admin@$DOMAIN"
EMAIL="$ASK_BLOCK_VALUE"

# The Bot token is read visibly (echo on, so a typo can be spotted)
# and shown in the per-answer confirmation too, exactly like the
# other answers — the user asked 2026-12-08 that it not be hidden;
# the summary shows its value as well.
ask_block 3 4 TG_BOT_TOKEN "Telegram Bot Token" "用于接收通知、管理网关（可留空跳过）" "" "" "将跳过 Bot 配置"
TG_BOT_TOKEN="$ASK_BLOCK_VALUE"

# The admin ID is the Bot's allow-list: without it the Bot answers
# nobody. If a token was given but the ID is empty, do not silently
# drop the token — re-prompt with the explanation, then ask
# explicitly whether to skip the Bot (default No: a bare Enter goes
# back to asking for the ID). Only a clear `y` discards the token.
TG_ADMIN_IDS=""
if [ -n "$TG_BOT_TOKEN" ]; then
	if [ "$NONINTERACTIVE" = "1" ]; then
		ask_block 4 4 TG_ADMIN_IDS "Telegram 管理员 ID" "你的 Telegram 数字 ID（不是用户名）" "" "" ""
		TG_ADMIN_IDS="$ASK_BLOCK_VALUE"
		if [ -z "$TG_ADMIN_IDS" ]; then
			info "未填写管理员 ID，Bot 不会响应任何人，已跳过 Bot 配置"
			TG_BOT_TOKEN=""
		fi
	else
		ADMIN_DETAIL="你的 Telegram 数字 ID（不是用户名）。获取方法：给 @userinfobot 发 /id，或问 @getmyid_bot"
		ADMIN_EXPLAINED=0
		while :; do
			ask_block 4 4 TG_ADMIN_IDS "Telegram 管理员 ID" "$ADMIN_DETAIL"
			TG_ADMIN_IDS="$ASK_BLOCK_VALUE"
			[ -n "$TG_ADMIN_IDS" ] && break
			if [ "$ADMIN_EXPLAINED" = "0" ]; then
				ADMIN_DETAIL="没有管理员 ID，Bot 不会响应任何人。请填写你的 Telegram 数字 ID（给 @userinfobot 发 /id 获取）"
				ADMIN_EXPLAINED=1
				continue
			fi
			printf '\n确认跳过 Bot 配置\n' >&2
			printf '  已填写 Bot Token，但没有管理员 ID，Bot 将无法使用。\n' >&2
			printf '  确认丢弃 Token 并跳过 Bot 配置？[y/N]\n' >&2
			printf '>\n' >&2
			read -r yn </dev/tty || true
			case "${yn:-N}" in
				y|Y)
					info "已跳过 Bot 配置（Bot Token 已丢弃）"
					TG_BOT_TOKEN=""
					TG_ADMIN_IDS=""
					break
					;;
			esac
		done
	fi
fi

# --- Summary: show everything collected, then one Enter to start. -----
if [ "$NONINTERACTIVE" = "0" ]; then
	printf '\n================ 安装信息确认 ================\n' >&2
	printf '  域名：%s\n' "$DOMAIN" >&2
	if [ -n "$EMAIL" ]; then
		printf '  证书邮箱：%s\n' "$EMAIL" >&2
	else
		printf '  证书邮箱：未填（将用 admin@%s）\n' "$DOMAIN" >&2
	fi
	if [ -n "$TG_BOT_TOKEN" ]; then
		printf '  Bot Token：%s\n' "$TG_BOT_TOKEN" >&2
		printf '  管理员 ID：%s\n' "$TG_ADMIN_IDS" >&2
	else
		printf '  Bot：未配置\n' >&2
	fi
	printf '==============================================\n' >&2
	printf '按回车开始安装，Ctrl+C 取消\n' >&2
	printf '>\n' >&2
	read -r _confirm </dev/tty || true
fi

WORK="$(mktemp -d /tmp/5gpn-install-XXXXXX)"
cleanup() {
	rm -rf "$WORK"
}
trap cleanup EXIT

# --- Source tree and local bootstrap --------------------------------------
URL="https://github.com/$REPO.git"
COMMIT="${PGW_COMMIT:-}"
if [ -n "$COMMIT" ] && ! [[ "$COMMIT" =~ ^[0-9a-f]{40}$ ]]; then
	die "PGW_COMMIT must be a full lowercase Git commit SHA"
fi
if [ -e "$SRC_DIR" ]; then
	[ ! -L "$SRC_DIR" ] && [ -d "$SRC_DIR/.git" ] || die "source directory $SRC_DIR is not a Git checkout"
	[ "$(git -C "$SRC_DIR" remote get-url origin)" = "$URL" ] || die "unexpected source repository in $SRC_DIR; set PGW_SRC_DIR to a fresh directory"
	STATUS="$(git -C "$SRC_DIR" status --porcelain)"
	[ -z "$STATUS" ] || die "source directory $SRC_DIR has uncommitted changes"
else
	git clone --no-checkout --quiet --branch main "$URL" "$SRC_DIR"
fi
git -C "$SRC_DIR" fetch --quiet "$URL" "${COMMIT:-refs/heads/main}"
TARGET="$(git -C "$SRC_DIR" rev-parse --verify 'FETCH_HEAD^{commit}')"
[ -z "$COMMIT" ] || [ "$TARGET" = "$COMMIT" ] || die "unexpected commit from $URL"
COMMIT="$TARGET"
git -C "$SRC_DIR" checkout --quiet --detach "$COMMIT"
info "building 5GPN-Next from $REPO at $COMMIT (linux/$ARCH)"
(cd "$SRC_DIR" && GOWORK=off go build -mod=readonly -o "$WORK/5gpn-ctl" ./cmd/5gpn-ctl)

# DOMAIN / EMAIL / TG_BOT_TOKEN / TG_ADMIN_IDS pass through from
# this script's environment (collected above, or set by the
# caller). PGW_NODE is passed through too, but only from the
# environment now — there is no landing-node prompt; exits are
# added later in the Bot. PGW_COMMIT pins the installed-commit
# marker to the commit the source tree and the bootstrap binary
# came from. The token is passed by environment, never on the
# command line (so it does not show in the process list).
# (RC is captured with || so `set -e` does not exit before the
# failure message below can print.)
RC=0
DOMAIN="$DOMAIN" EMAIL="${EMAIL:-}" PGW_NODE="${PGW_NODE:-}" \
	TG_BOT_TOKEN="${TG_BOT_TOKEN:-}" TG_ADMIN_IDS="${TG_ADMIN_IDS:-}" \
	PGW_COMMIT="$COMMIT" PGW_SRC_DIR="$SRC_DIR" \
	"$WORK/5gpn-ctl" || RC=$?
if [ "$RC" -ne 0 ]; then
	die "installer exited with status $RC; see /var/log/5gpn-install.log (a failed first install can be retried by re-running this script)"
fi
info "install finished; manage it with: sudo /opt/5gpn/bin/5gpn-ctl --status"
exit 0
