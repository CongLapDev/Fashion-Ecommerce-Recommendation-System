# Git Workflow — Solo Developer Cheatsheet
> Project: `hcl-fashion-ecommerce` | Strategy: **Simplified Git Flow**

---

## Cấu trúc nhánh

```
main   ──●────────────────────────●──────────────●──
          ↑ (skeleton commit)      ↑ (milestone)  ↑ (milestone)
          │                        │
dev    ───●──●──●──●──●──●──●──●──●──●──●──●──●──●──
             (công việc hàng ngày)
```

| Nhánh | Mục đích | Ai push? |
|-------|----------|----------|
| `main` | Bản ổn định, demo được | Chỉ merge từ `dev` |
| `dev` | Làm việc hàng ngày | Bạn push trực tiếp |

---

## Setup một lần (bạn đã push main rồi, làm bước này)

```bash
# Tạo nhánh dev từ main
git checkout -b dev
git push -u origin dev

# Từ giờ trở đi, luôn làm việc trên dev
```

---

## Luồng làm việc hàng ngày

```bash
# 1. Sáng bắt đầu — chắc chắn đang trên dev
git checkout dev
git status

# 2. Code...

# 3. Cuối ngày / xong 1 task — commit
git add .
git commit -m "feat(catalog): add product listing API"

# 4. Push lên GitHub
git push origin dev

# ✅ Xong! Lặp lại mỗi ngày.
```

---

## Conventional Commits — Các type phổ biến

Format: `<type>(<scope>): <mô tả ngắn>`

| Type | Dùng khi | Ví dụ |
|------|----------|-------|
| `feat` | Thêm tính năng mới | `feat(auth): add JWT login endpoint` |
| `fix` | Sửa bug | `fix(cart): correct total price calculation` |
| `chore` | Công việc không liên quan feature/bug | `chore: update pom.xml dependencies` |
| `refactor` | Tái cấu trúc code, không đổi behavior | `refactor(user): extract UserMapper class` |
| `docs` | Viết/sửa tài liệu | `docs(api): add product endpoint docs` |
| `test` | Thêm hoặc sửa test | `test(auth): add login service unit test` |
| `style` | Format code, không đổi logic | `style: fix indentation in UserService` |
| `perf` | Tối ưu hiệu năng | `perf(query): add index on product name` |
| `ci` | Thay đổi CI/CD config | `ci: add GitHub Actions workflow` |
| `build` | Build system, dependencies | `build: add Flyway migration plugin` |
| `revert` | Hoàn tác commit trước | `revert: revert "feat(auth): ..."` |

### Scope gợi ý cho project này

```
auth, user, catalog, cart, order, inventory, 
recommendation, notification, admin, config, db
```

### Ví dụ thực tế theo từng giai đoạn

```bash
# System Design phase
git commit -m "docs(architecture): add system architecture diagram"
git commit -m "docs(db): add ERD for user and product tables"
git commit -m "docs(api): add REST API design for auth module"

# Backend implementation
git commit -m "feat(auth): implement JWT authentication filter"
git commit -m "feat(catalog): add product search with pagination"
git commit -m "fix(order): fix status transition validation"
git commit -m "test(auth): add unit tests for AuthService"

# Frontend implementation  
git commit -m "feat(ui): add product listing page with filters"
git commit -m "feat(ui): implement shopping cart component"

# Config/infra
git commit -m "chore: add Flyway migration V1__create_users_table"
git commit -m "chore(docker): add backend Dockerfile"
```

---

## Khi nào merge dev → main?

Merge vào `main` khi đạt **milestone rõ ràng**:

```bash
# Ví dụ: xong System Design, hoặc xong module Auth
git checkout main
git merge dev --no-ff -m "chore: merge dev → main (milestone: auth module complete)"
git push origin main

# Quay lại dev để tiếp tục
git checkout dev
```

**Các milestone nên merge:**
- ✅ Xong Requirement Analysis + System Design
- ✅ Xong Database Migration (schema ổn định)
- ✅ Xong 1 module backend hoàn chỉnh
- ✅ Trước khi demo với giảng viên
- ✅ Trước ngày bảo vệ

---

## Xử lý các tình huống thường gặp

### Commit nhầm message
```bash
# Sửa commit gần nhất (chưa push)
git commit --amend -m "feat(auth): add correct message"

# Đã push rồi → đừng amend, tạo commit mới fix
git commit -m "fix(auth): correct typo in login response"
```

### Muốn hoàn tác file vừa sửa
```bash
git restore <file>        # Bỏ thay đổi chưa stage
git restore --staged <file>  # Unstage file đã add
```

### Xem lịch sử đẹp
```bash
git log --oneline --graph --all
```

### Lỡ commit lên main thay vì dev
```bash
git checkout dev
git cherry-pick <commit-hash>   # Đưa commit đó sang dev
git checkout main
git reset --hard HEAD~1         # Xóa commit khỏi main (nếu chưa push)
git push origin main --force    # (nếu đã push — cẩn thận)
```

---

## Tóm tắt 1 dòng

> **Dev hàng ngày:** `git add . → git commit -m "type(scope): msg" → git push origin dev`
>
> **Milestone:** `merge dev → main → push main`
