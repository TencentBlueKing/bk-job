# coding:utf-8
"""Offline regression tests for IAM v4 system model synchronization."""

import json
import os
import unittest
from unittest.mock import Mock, patch

import do_migrate as migration


SYSTEM_PATH = "/api/v1/open/rbac/model/systems/bk_job/"
GATEWAY_URL = "https://iam.example.com/api/bkiam/prod"
JOB_APIGATEWAY_URL = "https://bkapi.example.com/api/bk-job/prod"
CALLBACK_URL = JOB_APIGATEWAY_URL + "/api/v4/system/iam_resource_callback"


def response(status, body=None):
    text = json.dumps(body) if body is not None else ""
    return Mock(
        status_code=status,
        content=text.encode("utf-8"),
        text=text,
        url="",
        json=Mock(return_value=body),
    )


class SystemSyncTest(unittest.TestCase):
    def setUp(self):
        self.client = migration.IamV4Client("bk_job", "test-secret", GATEWAY_URL)
        self.desired = migration.render_system(
            {
                "id": "bk_job",
                "name": "Job",
                "clients": ["{{APP_CODE}}"],
                "managers": ["{{MANAGERS}}"],
                "callback_url": "{{JOB_APIGATEWAY_URL}}/api/v4/system/iam_resource_callback",
            },
            "bk_job",
            JOB_APIGATEWAY_URL + "/",
            [],
        )

    @patch.object(migration.requests, "request")
    def test_both_tenant_models_register_and_update_job_gateway_callback(self, request):
        for enabled in ("false", "true"):
            with self.subTest(tenant_enabled=enabled):
                model_dir = migration.resolve_model_dir(
                    os.path.dirname(__file__), enabled
                )
                payloads = migration.load_model_payloads(
                    model_dir, "bk_job", JOB_APIGATEWAY_URL, []
                )
                request.side_effect = [
                    response(404, {"error": {"code": "NOT_FOUND"}}),
                    response(201, {"data": {"id": "bk_job"}}),
                    response(
                        200, {"data": {"id": "bk_job", "callback_url": CALLBACK_URL}}
                    ),
                    response(204),
                ]
                for method in ("POST", "PUT"):
                    self.assertTrue(
                        migration.sync_system(self.client, "bk_job", payloads["system"])
                    )
                    args, kwargs = request.call_args
                    self.assertEqual(args[0], method)
                    self.assertEqual(kwargs["json"]["callback_url"], CALLBACK_URL)

    @patch.object(migration.requests, "request")
    def test_existing_system_updates_callback_without_id_or_omitted_managers(
        self, request
    ):
        request.side_effect = [
            response(
                200,
                {
                    "data": {
                        "id": "bk_job",
                        "callback_url": "",
                        "managers": ["existing-admin"],
                    }
                },
            ),
            response(204),
        ]
        self.assertTrue(migration.sync_system(self.client, "bk_job", self.desired))
        self.assertEqual(
            [call[0][0] for call in request.call_args_list], ["GET", "PUT"]
        )
        args, kwargs = request.call_args_list[1]
        self.assertEqual(args[1], GATEWAY_URL + SYSTEM_PATH)
        self.assertEqual(
            kwargs["json"],
            {
                "name": "Job",
                "clients": ["bk_job"],
                "callback_url": CALLBACK_URL,
            },
        )
        self.assertEqual(kwargs["headers"]["X-Bk-Tenant-Id"], "system")
        self.assertEqual(self.desired["id"], "bk_job")

    @patch.object(migration.requests, "request")
    def test_missing_system_is_created(self, request):
        request.side_effect = [
            response(404, {"error": {"code": "NOT_FOUND"}}),
            response(201, {"data": {"id": "bk_job"}}),
        ]
        self.assertTrue(migration.sync_system(self.client, "bk_job", self.desired))
        self.assertEqual(
            [call[0][0] for call in request.call_args_list], ["GET", "POST"]
        )
        args, kwargs = request.call_args_list[1]
        self.assertEqual(args[1], GATEWAY_URL + "/api/v1/open/rbac/model/systems/")
        self.assertEqual(kwargs["json"], self.desired)

    @patch.object(migration.requests, "request")
    def test_failed_or_invalid_query_never_creates_system(self, request):
        cases = [
            response(401, {"error": {"code": "UNAUTHORIZED"}}),
            response(500, {"error": {"code": "NOT_FOUND"}}),
            response(404, {"error": {"code": "OTHER"}}),
            response(404),
            response(200),
            response(200, []),
            response(200, {"data": {}}),
            response(200, {"data": {"id": "other_system"}}),
            response(200, {"error": {"code": "NOT_FOUND"}}),
        ]
        for resp in cases:
            with self.subTest(status=resp.status_code, body=resp.text):
                request.reset_mock()
                request.side_effect = None
                request.return_value = resp
                self.assertFalse(
                    migration.sync_system(self.client, "bk_job", self.desired)
                )
                request.assert_called_once()
                self.assertEqual(request.call_args[0][0], "GET")

    @patch.object(migration.requests, "request")
    def test_timeout_never_creates_system(self, request):
        request.side_effect = migration.requests.exceptions.Timeout("timed out")
        self.assertFalse(migration.sync_system(self.client, "bk_job", self.desired))
        request.assert_called_once()

    @patch.object(migration.requests, "request")
    def test_update_requires_204_and_no_business_error(self, request):
        for resp in [
            response(400),
            response(200),
            response(204, {"error": {"message": "rejected"}}),
        ]:
            with self.subTest(status=resp.status_code, body=resp.text):
                request.return_value = resp
                ok, _message = self.client.update_system("bk_job", self.desired)
                self.assertFalse(ok)

    @patch.object(migration.requests, "request")
    def test_create_requires_201_and_matching_id(self, request):
        for resp in [
            response(400),
            response(200, {"data": {"id": "bk_job"}}),
            response(201),
            response(201, {"data": {"id": "other_system"}}),
        ]:
            with self.subTest(status=resp.status_code, body=resp.text):
                request.return_value = resp
                ok, _message = self.client.register_system(self.desired)
                self.assertFalse(ok)

    @patch.object(migration.requests, "request")
    def test_dry_run_queries_but_never_writes(self, request):
        self.client.dry_run = True
        for resp in [
            response(200, {"data": {"id": "bk_job"}}),
            response(404, {"error": {"code": "NOT_FOUND"}}),
        ]:
            with self.subTest(status=resp.status_code):
                request.reset_mock()
                request.return_value = resp
                self.assertTrue(
                    migration.sync_system(self.client, "bk_job", self.desired)
                )
                request.assert_called_once()
                self.assertEqual(request.call_args[0][0], "GET")

    @patch.object(migration.requests, "request")
    def test_explicit_mutable_fields_are_sent_including_empty_values(self, request):
        request.return_value = response(204)
        fields = {"id": "bk_job", "description": "", "managers": []}
        self.assertTrue(self.client.update_system("bk_job", fields)[0])
        self.assertEqual(
            request.call_args[1]["json"], {"description": "", "managers": []}
        )
        rendered = migration.render_system(
            self.desired, "bk_job", JOB_APIGATEWAY_URL, ["admin"]
        )
        self.assertEqual(rendered["managers"], ["admin"])

    @patch.object(migration.requests, "request")
    @patch.object(migration, "sync_resource_types")
    def test_system_failure_stops_migration_even_when_ignore_fail_is_true(
        self, sync_types, request
    ):
        cases = [
            [response(403)],
            [response(200, {"data": {"id": "bk_job"}}), response(400)],
            [response(404, {"error": {"code": "NOT_FOUND"}}), response(400)],
        ]
        for replies in cases:
            with self.subTest(statuses=[resp.status_code for resp in replies]):
                request.side_effect = replies
                self.assertFalse(
                    migration.do_migrate(
                        os.path.join(os.path.dirname(__file__), "tenant_disable"),
                        GATEWAY_URL,
                        "bk_job",
                        "test-secret",
                        JOB_APIGATEWAY_URL,
                        [],
                        ignore_fail=True,
                    )
                )
                sync_types.assert_not_called()

    def test_cli_exits_nonzero_on_system_failure(self):
        args = [
            "do_migrate.py",
            "-t",
            GATEWAY_URL,
            "-a",
            "bk_job",
            "-s",
            "test-secret",
            "--job-apigateway-url",
            JOB_APIGATEWAY_URL,
        ]
        with (
            patch.object(migration.sys, "argv", args),
            patch.object(migration, "do_migrate", return_value=False),
        ):
            with self.assertRaises(SystemExit) as exc:
                migration.main()
        self.assertEqual(exc.exception.code, 1)


class RoleSyncTest(unittest.TestCase):
    @patch.object(migration.requests, "request")
    def test_remote_only_roles_are_preserved(self, request):
        client = migration.IamV4Client("bk_job", "test-secret", GATEWAY_URL)
        remote_roles = [{"id": "v3m_1", "actions": []}]
        for ignore_fail in (False, True):
            for desired in ([], [{"id": "user", "name": "User", "actions": []}]):
                with self.subTest(ignore_fail=ignore_fail, desired=desired):
                    request.reset_mock()
                    request.side_effect = [
                        response(200, {"data": {"results": remote_roles, "count": 1}}),
                        response(201),
                    ]
                    self.assertTrue(
                        migration.sync_roles(client, "bk_job", desired, ignore_fail)
                    )
                    methods = [call[0][0] for call in request.call_args_list]
                    self.assertEqual(methods, ["GET", "POST"] if desired else ["GET"])
                    if desired:
                        self.assertEqual(request.call_args[1]["json"], desired)

    @patch.object(migration.requests, "request")
    def test_declared_role_actions_are_still_synchronized(self, request):
        client = migration.IamV4Client("bk_job", "test-secret", GATEWAY_URL)
        old_action = {"id": "old_action", "resource_type_id": "biz"}
        new_action = {"id": "new_action", "resource_type_id": "biz"}
        desired = [{"id": "user", "actions": [new_action]}]
        remote = [
            {"id": "user", "actions": [old_action]},
            {"id": "v3m_1", "actions": [old_action]},
        ]
        request.side_effect = [
            response(200, {"data": {"results": remote, "count": 2}}),
            response(204),
            response(201),
        ]
        self.assertTrue(migration.sync_roles(client, "bk_job", desired, False))
        self.assertEqual(
            [call[0][0] for call in request.call_args_list], ["GET", "DELETE", "POST"]
        )
        action_url = (
            GATEWAY_URL + "/api/v1/open/model/systems/bk_job/roles/user/actions/"
        )
        self.assertEqual(request.call_args_list[1][0][1], action_url)
        self.assertEqual(request.call_args_list[1][1]["params"], {"ids": "old_action"})
        self.assertEqual(request.call_args_list[2][0][1], action_url)
        self.assertEqual(request.call_args_list[2][1]["json"], [new_action])


if __name__ == "__main__":
    unittest.main()
