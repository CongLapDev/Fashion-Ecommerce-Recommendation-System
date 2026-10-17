# Git workflow hiện hành — 17/10/2026

Theo .agents/memory/project-conventions.md: thay đổi lớn làm trên feature/[task-slug] hoặc fix/[task-slug], Conventional Commits và PR vào dev. Không mặc định push trực tiếp dev, không tự merge/force-push.

## Bắt đầu

~~~powershell
git status -sb
git fetch origin --prune
git switch dev
git merge --ff-only origin/dev
git switch -c feature/task-slug
~~~

Chỉ switch/fast-forward khi worktree phù hợp; nếu có thay đổi của người dùng thì giữ nguyên và xử lý có chủ đích. Không tự reset/stash.

## Kiểm tra và giao việc

Stage từng file/hunk theo scope; git diff --cached --name-status và --check. Không stage dump/log/.env/JWT/backups/node_modules. Chạy gate theo risk; backend từ backend/, frontend từ frontend/. Test/code/runtime evidence và docs không được đánh tráo.

Commit type: feat/fix/perf/refactor/test/docs/chore/build/ci. Shared-file changes của nhiều bước có thể stage theo hunk; commit trung gian nên compile được. Không amend/rebase commit đã publish khi chưa được cho phép.

~~~powershell
git add -- path/to/reviewed-file
git diff --cached --check
git commit -m "docs(architecture): sync current system design"
# Chỉ khi có lệnh push:
git push -u origin feature/task-slug
~~~

Xác minh SHA local/remote và divergence sau push. Tạo PR đúng base dev, chờ review; không fallback merge trực tiếp nếu user yêu cầu PR. Checkout hiện có nhánh master lịch sử, không tự tạo/đổi tên main.

## Cleanup sau merge

Fetch/prune, xác nhận tip feature là ancestor của origin/dev, chuyển dev và ff-only, dùng git branch -d để xóa local đã merge. Xóa đúng remote ref còn tồn tại khi được user yêu cầu; không xóa nhánh chưa merge hoặc dùng force deletion để bỏ kiểm tra.

Phase10/rec-improvement đã merge tại62a0c5a (PR#16); tên feature cũ là lịch sử, không phải nhánh còn tồn tại. Không xóa commit/data: nội dung đã merge vẫn trong dev.

## An toàn

Không hướng dẫn git reset --hard hoặc push --force như xử lý mặc định. Không đưa .env/test credentials lên PR. Tài nguyên DB/Redis/RabbitMQ smoke chỉ dọn đúng namespace có backup và quyền; git worktree clean không đồng nghĩa được xóa dữ liệu runtime.
