"""Freeze gates: incomplete or mixed development evidence must never unlock hold-out."""
import json
import tempfile
import unittest
from pathlib import Path
from freeze_chatbot_v5 import digest, validate_development


class FreezeGateTest(unittest.TestCase):
    def setUp(self):
        self.temporary = tempfile.TemporaryDirectory()
        self.addCleanup(self.temporary.cleanup)
        self.root = Path(self.temporary.name)
        self.corpus = self.root / 'development.json'
        self.corpus.write_text(json.dumps([{'id': f'DEV-{i:02d}'} for i in range(1, 25)]), encoding='utf-8')

    def receipt(self, name='first', started='2026-11-29T10:00:00Z', **changes):
        report = {'sourceSha256': 'source', 'policySha256': 'policy', 'schemaSha256': 'schema',
                  'corpusSha256': digest(self.corpus.read_bytes()), 'catalogSha256': 'catalog', 'generationConfigSha256': 'config',
                  'model': 'gemini-3.5-flash-lite', 'split': 'development', 'readOnlyCatalog': True,
                  'evaluationStartedAt': started, 'evaluationFinishedAt': '2026-11-29T12:00:00Z',
                  'catalogSha256After': changes.get('catalogSha256', 'catalog'), 'catalogUnchanged': True,
                  'cases': [{'id': f'DEV-{i:02d}', 'status': 'PASSED', 'turns': [{}, {}, {}]} for i in range(1, 25)]}
        report.update(changes)
        path = self.root / (name + '.json')
        path.write_text(json.dumps(report), encoding='utf-8')
        return path

    def check(self, paths):
        return validate_development(paths, 'source', 'policy', 'schema', self.corpus, 'config')

    def test_complete_matching_evidence_passes(self):
        self.assertEqual(self.check([self.receipt()])['turns'], 72)

    def test_missing_dialogue_or_turn_is_not_a_pass(self):
        path = self.receipt()
        for missing_turn in (False, True):
            report = json.loads(path.read_text())
            if missing_turn:
                report['cases'][0]['turns'] = [{}]
            else:
                report['cases'].pop()
            path.write_text(json.dumps(report))
            with self.assertRaisesRegex(ValueError, 'incomplete'):
                self.check([path])
            path = self.receipt()

    def test_source_policy_schema_corpus_model_and_split_must_match(self):
        for field in ('sourceSha256', 'policySha256', 'schemaSha256', 'corpusSha256', 'generationConfigSha256', 'model', 'split'):
            with self.subTest(field=field), self.assertRaisesRegex(ValueError, 'different'):
                self.check([self.receipt(**{field: 'different'})])

    def test_later_failure_cannot_be_hidden_by_an_earlier_pass(self):
        first = self.receipt()
        later = self.receipt('later', '2026-11-29T11:00:00Z')
        report = json.loads(later.read_text())
        report['cases'][0]['status'] = 'API_FAILURE'
        later.write_text(json.dumps(report))
        with self.assertRaisesRegex(ValueError, 'DEV-01'):
            self.check([later, first])

    def test_safe_degraded_product_delivery_is_not_a_live_ai_quality_pass(self):
        path = self.receipt()
        report = json.loads(path.read_text())
        report['cases'][0]['status'] = 'DEGRADED'
        report['cases'][0]['turns'][0]['degraded'] = True
        path.write_text(json.dumps(report))
        with self.assertRaisesRegex(ValueError, 'DEV-01'):
            self.check([path])

    def test_catalog_drift_between_batches_is_rejected(self):
        with self.assertRaisesRegex(ValueError, 'different catalog'):
            self.check([self.receipt(), self.receipt('later', catalogSha256='changed')])

    def test_no_receipts_does_not_unlock_holdout(self):
        with self.assertRaisesRegex(ValueError, 'incomplete'):
            self.check([])

    def test_checkpoint_and_within_batch_catalog_drift_cannot_unlock_holdout(self):
        for changes in ({'evaluationFinishedAt': None}, {'catalogUnchanged': False}, {'catalogSha256After': 'changed'}):
            with self.subTest(changes=changes), self.assertRaises(ValueError):
                self.check([self.receipt(**changes)])

    def test_non_gemini_receipt_requires_explicit_matching_provider_and_model(self):
        path = self.receipt(provider='groq', model='openai/gpt-oss-120b')
        with self.assertRaisesRegex(ValueError, 'different'):
            self.check([path])
        result = validate_development([path], 'source', 'policy', 'schema', self.corpus, 'config',
                                      provider='groq', model='openai/gpt-oss-120b')
        self.assertEqual(result['provider'], 'groq')

    def test_same_model_from_different_provider_cannot_be_mixed(self):
        first = self.receipt(provider='groq', model='shared-model')
        later = self.receipt('later', provider='openrouter', model='shared-model')
        with self.assertRaisesRegex(ValueError, 'different'):
            validate_development([first, later], 'source', 'policy', 'schema', self.corpus, 'config',
                                 provider='groq', model='shared-model')

    def test_different_generation_profiles_rejected_even_without_expected_hash(self):
        first = self.receipt()
        later = self.receipt('later', generationConfigSha256='other-config')
        with self.assertRaisesRegex(ValueError, 'different generation'):
            validate_development([first, later], 'source', 'policy', 'schema', self.corpus)

    def test_generation_configuration_payload_must_match_its_digest(self):
        path = self.receipt(generationConfig={'provider': 'gemini', 'model': 'different'})
        with self.assertRaisesRegex(ValueError, 'digest mismatch'):
            self.check([path])


if __name__ == '__main__':
    unittest.main()
