#!/usr/bin/env bash
# Üçüncü taraf Claude Code skill'lerini .claude/skills/ altına kurar (proje skill'i olarak).
#
# - Her repo belirli bir commit'e sabitlenir; o commit tek başına (--depth 1) indirilir.
# - Yalnızca SKILL.md ve skill klasöründeki .md referans dosyaları ile lisans dosyaları kopyalanır.
#   Betik, hook, SessionStart kancası, ajan tanımı (agents/*.yaml) ve eklenti bildirimi KOPYALANMAZ.
# - .claude/skills/ git'e girmez (.gitignore). SessionStart hook'u her oturumda bu betiği çalıştırır;
#   skill'ler zaten kuruluysa (aynı sürüm damgası) hemen çıkar.
# - Ağ yoksa ya da bir repo inmezse oturumu bozmaz: uyarı yazar, 0 ile çıkar.
# Seçim gerekçeleri ve kullanım kanıtları: docs/SKILLS.md
git -C "$(dirname "$0")/.." config core.hooksPath .githooks 2>/dev/null || true  # UYUM #42: gönderim öncesi derleme denetimi
set -u
KOK="$(cd "$(dirname "$0")/.." && pwd)"
HEDEF="$KOK/.claude/skills"
DAMGA="$HEDEF/.kurulum"

# repo | commit | skill yolları (boşlukla)
LISTE=$(cat <<'EOF'
blader/humanizer|a32f24407364c74c812b43c15926d638bee1e072|.=humanizer
anthropics/skills|e4bb5d960d87126ff3b3a8af1a104b7db67560ba|skills/frontend-design skills/webapp-testing skills/skill-creator
obra/superpowers|22f0b463e7a5e579904dd6211a520321035526f7|skills/brainstorming skills/writing-plans skills/executing-plans skills/test-driven-development skills/systematic-debugging skills/verification-before-completion skills/dispatching-parallel-agents
chrisbanes/skills|47a65a24cd3c7859087cb26041bc43e91cb2cd67|skills/compose-component-design skills/compose-state-and-effects skills/compose-performance skills/compose-animations
rcosteira79/android-skills|fa39ae26f224fac45b32280f66ac839ae57b4c64|plugins/android-skills/skills/compose plugins/android-skills/skills/android-ux plugins/android-skills/skills/kmp-boundaries
kensaurus/skills|088aafcaa77a03444d1b5b4c497deec5e8e71373|skills/audit-ux skills/audit-accessibility skills/enhance-pwa skills/audit-ui-states skills/plan-antislop skills/audit-uiux-design-system skills/audit-security skills/audit-performance skills/plan-privacy-compliance
raphaelsalaja/skill|f2ebb04413252993c5245f5920fdf91b09b1915e|skills/sounds-on-the-web
Neanderthal/omr-notes|bddff2e5d133444168fc6d82e65ddc7f7bc811f5|skills/omr-notes
EOF
)
SURUM=$(sha256sum "$0" | cut -c1-16)  # betik (liste ve kurallar) değişince yeniden kurulur

if [ -f "$DAMGA" ] && [ "$(cat "$DAMGA")" = "$SURUM" ]; then
  exit 0
fi

GECICI=$(mktemp -d)
trap 'rm -rf "$GECICI"' EXIT
mkdir -p "$HEDEF"
HATA=0

while IFS='|' read -r repo commit yollar; do
  [ -z "$repo" ] && continue
  d="$GECICI/$(echo "$repo" | tr / _)"
  if ! (git init -q "$d" && cd "$d" && git remote add origin "https://github.com/$repo" \
        && GIT_LFS_SKIP_SMUDGE=1 git fetch -q --depth 1 origin "$commit" && git checkout -q FETCH_HEAD) 2>"$GECICI/hata.txt"; then
    echo "skills_kur: $repo@$commit indirilemedi: $(tr '\n' ' ' < "$GECICI/hata.txt")" >&2
    HATA=1; continue
  fi
  for y in $yollar; do
    kaynak="${y%%=*}"; ad="${y#*=}"
    [ "$ad" = "$y" ] && ad=$(basename "$kaynak")
    src="$d/$kaynak"
    if [ ! -f "$src/SKILL.md" ]; then echo "skills_kur: $repo/$kaynak içinde SKILL.md yok" >&2; HATA=1; continue; fi
    rm -rf "$HEDEF/$ad"; mkdir -p "$HEDEF/$ad"
    # Yalnızca Markdown (SKILL.md + referanslar) ve lisans dosyaları; kök skill'de alt skill klasörleri hariç
    (cd "$src" && find . -type f \( -name '*.md' -o -iname 'LICENSE*' -o -iname 'ATTRIBUTION*' \) \
        -not -path './.git/*' -not -path './.github/*' -not -path './.claude-plugin/*' -not -path './.cursor-plugin/*' \
        -not -iname 'README*' -not -iname 'CHANGELOG*' -not -iname 'CONTRIBUTING*' -not -iname 'AGENTS.md' -not -iname 'CLAUDE.md') | while read -r f; do
      mkdir -p "$HEDEF/$ad/$(dirname "$f")"; cp "$src/$f" "$HEDEF/$ad/$f"
    done
    printf '%s@%s:%s\n' "$repo" "$commit" "$kaynak" > "$HEDEF/$ad/.kaynak"
  done
done <<< "$LISTE"

if [ "$HATA" = 0 ]; then
  echo "$SURUM" > "$DAMGA"
  echo "skills_kur: $(find "$HEDEF" -name SKILL.md | wc -l) skill kuruldu → $HEDEF"
else
  echo "skills_kur: bazı skill'ler kurulamadı (yukarıdaki hatalar); bir sonraki oturumda yeniden denenecek." >&2
fi
exit 0
