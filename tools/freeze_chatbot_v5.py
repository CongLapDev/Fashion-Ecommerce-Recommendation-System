"""Record or verify chatbot sources and exported runtime contracts; never reads .env or secrets."""
import argparse
import hashlib
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SCOPES = [
    "backend/pom.xml",
    "backend/src/main/java/com/conglapdev/fashionecommerce/chat/**/*.java",
    "backend/src/main/java/com/conglapdev/fashionecommerce/shared/read/Chat*.java",
    "backend/src/main/java/com/conglapdev/fashionecommerce/shared/read/ClientIpReader.java",
    "backend/src/main/java/com/conglapdev/fashionecommerce/catalog/service/ChatCatalogAdapter.java",
    "backend/src/main/java/com/conglapdev/fashionecommerce/inventory/service/ChatInventoryAdapter.java",
    "backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/ChatRecommendationAdapter.java",
    "backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/ClientIpResolver.java",
    "backend/src/main/java/com/conglapdev/fashionecommerce/shared/config/SecurityConfig.java",
    "backend/src/main/java/com/conglapdev/fashionecommerce/shared/exception/GlobalExceptionHandler.java",
    "backend/src/main/resources/application*.yml",
    "backend/src/test/java/com/conglapdev/fashionecommerce/chat/**/*.java",
    "backend/src/test/resources/chat-v5/*.json",
    "frontend/src/api/chatbot.ts", "frontend/src/api/client.ts",
    "frontend/src/hooks/useChatbot.ts", "frontend/src/components/ChatWidget*",
    "frontend/src/components/StoreLayout.tsx", "frontend/src/utils/sse.ts", "frontend/src/utils/errors.js",
    "frontend/src/test/chat*.test.*", "frontend/package.json", "frontend/package-lock.json",
    "infrastructure/production/Caddyfile", "tools/chatbot-browser-smoke.cjs",
    "tools/freeze_chatbot_v5.py", "tools/test_freeze_chatbot_v5.py", "tools/run_chat_v5_evaluation.ps1",
]


def digest(data):
    return hashlib.sha256(data).hexdigest()


def canonical(value):
    return json.dumps(value, ensure_ascii=False, sort_keys=True, separators=(",", ":")).encode("utf-8")


def sources():
    files = {p for scope in SCOPES for p in ROOT.glob(scope) if p.is_file()}
    return {p.relative_to(ROOT).as_posix(): digest(p.read_bytes()) for p in sorted(files)}


def validate_development(paths, source_hash, policy_hash, schema_hash, corpus_path=None, generation_config_hash=None,
                         provider="gemini", model="gemini-3.5-flash-lite"):
    corpus_path = corpus_path or ROOT / "backend/src/test/resources/chat-v5/development.json"
    expected = {row["id"] for row in json.loads(corpus_path.read_text(encoding="utf-8"))}
    if len(expected) != 24:
        raise ValueError("Development manifest must contain 24 unique dialogues")
    corpus_hash = digest(corpus_path.read_bytes())
    if not paths:
        raise ValueError("No development receipts for this source; step 7 is incomplete")
    reports = [(path, json.loads(path.read_text(encoding="utf-8"))) for path in set(paths)]
    reports.sort(key=lambda item: item[1].get("evaluationStartedAt", ""))
    latest, catalogs, receipts, profiles = {}, set(), [], set()
    for path, report in reports:
        wanted = {"sourceSha256": source_hash, "policySha256": policy_hash, "schemaSha256": schema_hash,
                  "corpusSha256": corpus_hash, "model": model, "split": "development"}
        if generation_config_hash is not None:
            wanted["generationConfigSha256"] = generation_config_hash
        if report.get("provider", "gemini") != provider or any(report.get(key) != value for key, value in wanted.items()):
            raise ValueError("Development receipt uses a different source/policy/schema/corpus/provider/model/profile/split: " + str(path))
        profile_hash = report.get("generationConfigSha256")
        if not profile_hash:
            raise ValueError("Development receipt is missing generation profile: " + str(path))
        profiles.add(profile_hash)
        config = report.get("generationConfig")
        if config is not None and digest(canonical(config)) != profile_hash:
            raise ValueError("Development receipt generation profile digest mismatch: " + str(path))
        if not report.get("evaluationStartedAt") or not report.get("catalogSha256") or report.get("readOnlyCatalog") is not True:
            raise ValueError("Development receipt is missing provenance: " + str(path))
        if not report.get("evaluationFinishedAt"):
            raise ValueError("Development receipt is unfinished: " + str(path))
        if report.get("catalogUnchanged") is not True or report.get("catalogSha256After") != report["catalogSha256"]:
            raise ValueError("Catalog changed within a development batch: " + str(path))
        catalogs.add(report["catalogSha256"])
        receipts.append({"path": str(path), "sha256": digest(path.read_bytes()), "startedAt": report["evaluationStartedAt"]})
        for row in report["cases"]:
            if row["id"] not in expected:
                raise ValueError("Unexpected development case ID: " + row["id"])
            latest[row["id"]] = row
    if len(catalogs) != 1:
        raise ValueError("Development receipts use different catalog snapshots")
    if len(profiles) != 1:
        raise ValueError("Development receipts use different generation profiles")
    unfinished = sorted(case for case in expected if case not in latest or latest[case]["status"] != "PASSED" or len(latest[case]["turns"]) < 3)
    if unfinished:
        raise ValueError("Step 7 incomplete; latest attempt not passed: " + ", ".join(unfinished))
    return {"status": "PASSED", "dialogues": 24, "turns": sum(len(row["turns"]) for row in latest.values()),
            "catalogSha256": next(iter(catalogs)), "corpusSha256": corpus_hash, "provider": provider,
            "model": model, "generationConfigSha256": next(iter(profiles)), "receipts": receipts}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--contracts", type=Path, help="Directory exported by AiV5ContractExportTest")
    parser.add_argument("--manifest", type=Path, default=ROOT / "docs/testing/chat-v5-freeze.json")
    parser.add_argument("--verify", action="store_true")
    parser.add_argument("--fingerprint", action="store_true", help="Print current source digest without freezing")
    parser.add_argument("--provider", choices=("gemini", "groq", "openrouter"), help="Require this selected provider")
    parser.add_argument("--model", help="Require this exact requested model")
    parser.add_argument("--development-report", type=Path, action="append", default=[], help="Additional development receipt; same-source standard runner receipts are included automatically")
    args = parser.parse_args()
    current = sources()
    if args.fingerprint:
        print(json.dumps({"sourceSha256": digest(canonical(current))}))
        return
    if args.verify:
        if not args.manifest.is_file():
            raise SystemExit("No accepted freeze manifest; development must pass before hold-out")
        frozen = json.loads(args.manifest.read_text(encoding="utf-8"))
        if args.provider and frozen.get("provider", "gemini") != args.provider:
            raise SystemExit("Frozen provider does not match selected provider")
        if args.model and frozen.get("model") != args.model:
            raise SystemExit("Frozen model does not match selected model")
        if frozen.get("development", {}).get("status") != "PASSED" or frozen["development"].get("dialogues") != 24:
            raise SystemExit("Development gate is incomplete; hold-out is not unlocked")
        changed = sorted(k for k in set(current) | set(frozen["files"]) if current.get(k) != frozen["files"].get(k))
        if changed:
            raise SystemExit("Frozen source changed: " + ", ".join(changed))
        if digest(canonical(current)) != frozen["sourceSha256"]:
            raise SystemExit("Manifest source digest mismatch")
        contracts = args.manifest.parent / "chat-v5-contracts"
        if digest((contracts / "policy.txt").read_bytes()) != frozen["policySha256"]:
            raise SystemExit("Frozen policy digest mismatch")
        if digest(canonical(json.loads((contracts / "tools.json").read_text(encoding="utf-8")))) != frozen["schemaSha256"]:
            raise SystemExit("Frozen schema digest mismatch")
        if digest(canonical(json.loads((contracts / "generation-config.json").read_text(encoding="utf-8")))) != frozen["generationConfigSha256"]:
            raise SystemExit("Frozen generation config digest mismatch")
        print(json.dumps({"verified": True, "sourceSha256": frozen["sourceSha256"]}))
        return
    if args.contracts is None:
        parser.error("--contracts is required when recording a freeze")
    policy = (args.contracts / "policy.txt").read_bytes()
    schema = canonical(json.loads((args.contracts / "tools.json").read_text(encoding="utf-8")))
    config = json.loads((args.contracts / "generation-config.json").read_text(encoding="utf-8"))
    identity_path = args.contracts / "identity.json"
    identity = json.loads(identity_path.read_text(encoding="utf-8")) if identity_path.is_file() else {}
    provider = args.provider or identity.get("provider", config.get("provider", "gemini"))
    model = args.model or identity.get("model", config.get("model", config.get("requestedModel", "gemini-3.5-flash-lite")))
    if identity.get("provider", provider) != provider or identity.get("model", model) != model:
        raise SystemExit("Exported identity does not match selected provider/model")
    if config.get("provider", provider) != provider or config.get("model", config.get("requestedModel", model)) != model:
        raise SystemExit("Exported generation profile does not match selected provider/model")
    config_bytes = canonical(config)
    paths = list(args.development_report)
    for path in ROOT.glob("backend/target/chat-v5-evaluations/*/target/evaluation.json"):
        report = json.loads(path.read_text(encoding="utf-8"))
        if (report.get("sourceSha256") == digest(canonical(current)) and report.get("split") == "development"
                and report.get("provider", "gemini") == provider and report.get("model") == model
                and report.get("generationConfigSha256") == digest(config_bytes)):
            paths.append(path)
    try:
        development = validate_development(paths, digest(canonical(current)), digest(policy), digest(schema),
                                           generation_config_hash=digest(config_bytes), provider=provider, model=model)
    except ValueError as error:
        raise SystemExit(str(error)) from None
    destination = args.manifest.parent / "chat-v5-contracts"
    destination.mkdir(parents=True, exist_ok=True)
    (destination / "policy.txt").write_bytes(policy)
    (destination / "tools.json").write_bytes(schema + b"\n")
    (destination / "generation-config.json").write_bytes(config_bytes + b"\n")
    result = {"version": 6, "provider": provider, "model": model, "generationConfig": config,
              "generationConfigSha256": digest(config_bytes), "maxGenerationsPerTurn": 5, "maxReadToolsPerTurn": 3,
              "turnDeadlineSeconds": 50, "scope": SCOPES, "files": current,
              "sourceSha256": digest(canonical(current)), "policySha256": digest(policy),
              "schemaSha256": digest(schema), "development": development, "holdOutStatus": "AWAITING_USER_SUPPLIED_CORPUS"}
    args.manifest.write_text(json.dumps(result, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(json.dumps({k: result[k] for k in ("sourceSha256", "policySha256", "schemaSha256", "holdOutStatus")}))


if __name__ == "__main__":
    main()
