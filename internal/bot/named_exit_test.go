package bot

import (
	"context"
	"os"
	"path/filepath"
	"strings"
	"testing"

	"github.com/Xiuyixx/5GPN-X/internal/rules"
)

func TestBotRulesNamedDefaultExit(t *testing.T) {
	m := fix11Manager(t)
	dir := t.TempDir()
	s := rules.NewStore()
	s.RulesPath = filepath.Join(dir, "rules.conf")
	s.DefaultPath = ""
	s.LockFile = filepath.Join(dir, "lock")
	s.CurrentExit = filepath.Join(dir, "current-exit")
	s.RulesetCache = dir
	s.Client = fakeRulesetClient()
	reloads := 0
	ops := NewLiveOps(LiveOpsOptions{Manager: m, Rules: s, ReloadGateway: func(context.Context) error { reloads++; return nil }})
	// The bot can add a named exit after its rule store has been initialized.
	if _, err := m.AddExitURI("HK-HKT", "ss://YWVzLTI1Ni1nY206cGFzc3dvcmQ@10.0.0.1:8388#HK-HKT"); err != nil {
		t.Fatal(err)
	}
	if err := os.WriteFile(s.CurrentExit, []byte("HK-HKT\n"), 0600); err != nil {
		t.Fatal(err)
	}
	ctx := context.Background()
	for i, input := range []string{"DOMAIN,example.org,direct", "DOMAIN,example.org,proxy:node1\nFINAL,HK-HKT"} {
		if msg := ops.SetRules(ctx, input); reloads != i+1 {
			t.Fatal(msg)
		}
		model, err := s.Compile()
		if err != nil || model.Final != "proxy:HK-HKT" {
			t.Fatalf("wrong FINAL: %+v, %v", model, err)
		}
	}
	before, err := os.ReadFile(s.RulesPath)
	if err != nil {
		t.Fatal(err)
	}
	for _, bad := range []string{"FINAL,proxy:missing", "DOMAIN,example.org,missing"} {
		msg := ops.SetRules(ctx, bad)
		after, err := os.ReadFile(s.RulesPath)
		if err != nil || !strings.Contains(msg, "失败") || reloads != 2 || string(before) != string(after) {
			t.Fatalf("invalid write: %s, %v", msg, err)
		}
	}
}
