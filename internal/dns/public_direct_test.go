package dns

import (
	"errors"
	"testing"

	mdns "github.com/miekg/dns"
)

func TestPublicDirectNetworkSwitch(t *testing.T) {
	const gateway, upstream = "198.51.100.9", "93.184.216.34"
	const mobile, wifi = "172.22.1.5", "203.0.113.7"
	p, err := NewPipeline(Config{GatewayIP: "172.22.0.1", PublicGatewayIP: gateway, PublicDirect: true, Engine: testEngine(t)}, testExchanger())
	if err != nil {
		t.Fatal(err)
	}
	// Reuse the pipeline and its cache across both network transitions.
	for _, src := range []string{mobile, wifi, mobile} {
		for _, name := range []string{"google.com", "example.com", "baidu.com"} {
			want := gateway
			if src == wifi || name == "baidu.com" {
				want = upstream
			}
			r := serve(t, p, name, mdns.TypeA, src)
			if len(r.Answer) != 1 || r.Answer[0].(*mdns.A).A.String() != want {
				t.Fatalf("%s %s: %v want %s", src, name, r, want)
			}
		}
		if r := serve(t, p, "dns.google", mdns.TypeA, src); r.Rcode != mdns.RcodeNameError {
			t.Fatalf("block lost: %v", r)
		}
	}
	if r := serve(t, p, "example.com", mdns.TypeMX, wifi); r.Rcode != mdns.RcodeRefused {
		t.Fatalf("public MX: %v", r)
	}
}

func TestPublicDirectLimits(t *testing.T) {
	p, err := NewPipeline(Config{GatewayIP: "198.51.100.9", PublicDirect: true, PublicRatePerMin: 1, PublicRateBurst: 1, Engine: testEngine(t)}, testExchanger())
	if err != nil {
		t.Fatal(err)
	}
	const src = "203.0.113.7"
	if r := serve(t, p, "google.com", mdns.TypeA, src); r.Rcode != mdns.RcodeSuccess {
		t.Fatal(r)
	}
	if r := serve(t, p, "www.google.com", mdns.TypeA, src); r.Rcode != mdns.RcodeRefused || p.PublicRateLimited() != 1 {
		t.Fatal(r)
	}
}

func TestPublicDirectUpstreamFailure(t *testing.T) {
	ex := &fakeExchanger{handle: func(*mdns.Msg, string, string) (*mdns.Msg, error) { return nil, errors.New("offline") }}
	p, err := NewPipeline(Config{GatewayIP: "198.51.100.9", PublicDirect: true, Engine: testEngine(t)}, ex)
	if err != nil {
		t.Fatal(err)
	}
	for _, name := range []string{"google.com", "example.com"} {
		r := serve(t, p, name, mdns.TypeA, "203.0.113.7")
		if r.Rcode != mdns.RcodeServerFailure || len(r.Answer) != 0 {
			t.Fatalf("unexpected fallback: %v", r)
		}
	}
}
