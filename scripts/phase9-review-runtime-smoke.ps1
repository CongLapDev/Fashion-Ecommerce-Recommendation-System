param(
    [string]$BaseUrl = "http://localhost:18080/api",
    [string]$PostgresContainer = "fashion_ecommerce_postgres"
)

$ErrorActionPreference = "Stop"

function Invoke-Psql {
    param([Parameter(Mandatory)][string]$Sql)

    $result = $Sql | & docker exec -i $PostgresContainer sh -c 'exec psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -v ON_ERROR_STOP=1 -qAt'
    if ($LASTEXITCODE -ne 0) {
        throw "psql failed with exit code $LASTEXITCODE"
    }
    return $result
}

function Invoke-JsonApi {
    param(
        [Parameter(Mandatory)][string]$Method,
        [Parameter(Mandatory)][string]$Path,
        [object]$Body,
        [string]$Token
    )

    $headers = @{}
    if ($Token) {
        $headers.Authorization = "Bearer $Token"
    }
    $parameters = @{
        Method = $Method
        Uri = "$BaseUrl$Path"
        Headers = $headers
        ContentType = "application/json"
        TimeoutSec = 20
    }
    if ($null -ne $Body) {
        $parameters.Body = $Body | ConvertTo-Json -Depth 8 -Compress
    }
    return Invoke-RestMethod @parameters
}

function Wait-ForNotification {
    param(
        [Parameter(Mandatory)][Guid]$UserId,
        [Parameter(Mandatory)][string]$Title
    )

    for ($attempt = 1; $attempt -le 20; $attempt++) {
        $count = Invoke-Psql "SELECT COUNT(*) FROM notifications WHERE user_id = '$UserId' AND title = '$Title';"
        if ([int]$count -gt 0) {
            return
        }
        Start-Sleep -Milliseconds 500
    }
    throw "RabbitMQ listener did not create '$Title' notification for $UserId"
}

$suffix = [Guid]::NewGuid().ToString("N").Substring(0, 10)
$customerId = [Guid]::NewGuid()
$adminId = [Guid]::NewGuid()
$categoryId = [Guid]::NewGuid()
$brandId = [Guid]::NewGuid()
$productId = [Guid]::NewGuid()
$variantId = [Guid]::NewGuid()
$orderId = [Guid]::NewGuid()
$orderItemId = [Guid]::NewGuid()
$customerEmail = "phase9.customer.$suffix@example.test"
$adminEmail = "phase9.admin.$suffix@example.test"
$customerUsername = "p9c_$suffix"
$adminUsername = "p9a_$suffix"
$password = "Phase9Smoke!2026"
$passwordHash = '$2a$10$tCok7jRpBlXSeV4QTtcSuubR0EEoLXzPAf6A0vFxycH./1xIDdqw6'
$reviewId = $null

try {
    $health = Invoke-JsonApi -Method Get -Path "/actuator/health"
    if ($health.status -ne "UP") {
        throw "Backend health is not UP"
    }

    Invoke-Psql @"
INSERT INTO users (id, email, username, password_hash, full_name, status, email_verified_at)
VALUES
('$customerId', '$customerEmail', '$customerUsername', '$passwordHash', 'Phase 9 Customer', 'ACTIVE', NOW()),
('$adminId', '$adminEmail', '$adminUsername', '$passwordHash', 'Phase 9 Admin', 'ACTIVE', NOW());
INSERT INTO user_roles (user_id, role_id)
SELECT '$customerId', id FROM roles WHERE name = 'ROLE_CUSTOMER';
INSERT INTO user_roles (user_id, role_id)
SELECT '$adminId', id FROM roles WHERE name = 'ROLE_ADMIN';
INSERT INTO categories (id, name, slug) VALUES ('$categoryId', 'Phase 9 Category', 'phase9-category-$suffix');
INSERT INTO brands (id, name, slug) VALUES ('$brandId', 'Phase 9 Brand $suffix', 'phase9-brand-$suffix');
INSERT INTO products (id, category_id, brand_id, name, slug, status, base_price)
VALUES ('$productId', '$categoryId', '$brandId', 'Phase 9 Runtime Product', 'phase9-product-$suffix', 'ACTIVE', 100000);
INSERT INTO product_variants (id, product_id, sku, price)
VALUES ('$variantId', '$productId', 'P9-$suffix', 100000);
INSERT INTO orders (
    id, order_number, user_id, shipping_name, shipping_phone, shipping_province,
    shipping_district, shipping_street, shipping_method, subtotal, shipping_fee,
    discount_amount, total_amount, payment_method, payment_status, status)
VALUES (
    '$orderId', 'P9$suffix', '$customerId', 'Phase 9 Customer', '0900000000', 'HCM',
    'District 1', 'Runtime Street', 'STANDARD', 100000, 0,
    0, 100000, 'COD', 'PAID', 'DELIVERED');
INSERT INTO order_items (
    id, order_id, variant_id, product_id, product_name_snapshot, variant_sku_snapshot,
    unit_price_snapshot, quantity, subtotal)
VALUES (
    '$orderItemId', '$orderId', '$variantId', '$productId', 'Phase 9 Runtime Product',
    'P9-$suffix', 100000, 1, 100000);
"@ | Out-Null

    $customerLogin = Invoke-JsonApi -Method Post -Path "/v1/auth/login" -Body @{
        email = $customerEmail
        password = $password
    }
    $adminLogin = Invoke-JsonApi -Method Post -Path "/v1/auth/login" -Body @{
        email = $adminEmail
        password = $password
    }
    $customerToken = $customerLogin.data.accessToken
    $adminToken = $adminLogin.data.accessToken
    if (-not $customerToken -or -not $adminToken) {
        throw "HTTP login did not return both JWT access tokens"
    }

    $eligibility = Invoke-JsonApi -Method Get -Path "/v1/products/$productId/reviews/eligibility?orderItemId=$orderItemId" -Token $customerToken
    if (-not $eligibility.data.eligible -or $eligibility.data.orderItemId -ne $orderItemId.ToString()) {
        throw "Explicit orderItemId eligibility check failed"
    }

    $created = Invoke-JsonApi -Method Post -Path "/v1/reviews" -Token $customerToken -Body @{
        productId = $productId
        orderItemId = $orderItemId
        rating = 5
        content = "Phase 9 runtime review"
    }
    $reviewId = [Guid]$created.data.id
    if ($created.data.status -ne "PENDING") {
        throw "Created review was not PENDING"
    }

    Wait-ForNotification -UserId $customerId -Title "Review Submitted"
    Wait-ForNotification -UserId $adminId -Title "New Review Pending Moderation"

    $approved = Invoke-JsonApi -Method Put -Path "/v1/admin/reviews/$reviewId/status" -Token $adminToken -Body @{
        status = "APPROVED"
    }
    if ($approved.data.status -ne "APPROVED") {
        throw "Admin approval did not return APPROVED"
    }

    $summary = Invoke-JsonApi -Method Get -Path "/v1/products/$productId/reviews/summary"
    $publicReviews = Invoke-JsonApi -Method Get -Path "/v1/products/$productId/reviews?page=0&size=20"
    $publicReview = $publicReviews.data.content | Where-Object { $_.id -eq $reviewId.ToString() } | Select-Object -First 1
    if ($summary.data.reviewCount -ne 1 -or $summary.data.avgRating -ne 5) {
        throw "Public summary did not reflect the approved review"
    }
    if (-not $publicReview -or $publicReview.authorName -ne "Phase 9 Customer") {
        throw "Public review did not expose the expected authorName"
    }
    if ($publicReview.PSObject.Properties.Name -contains "userId") {
        throw "Public review leaked userId"
    }

    [pscustomobject]@{
        BackendHealth = $health.status
        CustomerLoginJwt = "PASS"
        AdminLoginJwt = "PASS"
        ExplicitOrderItemEligibility = "PASS"
        ReviewCreatedStatus = $created.data.status
        RabbitCustomerNotification = "PASS"
        RabbitAdminNotification = "PASS"
        AdminModerationStatus = $approved.data.status
        PublicReviewCount = $summary.data.reviewCount
        PublicAverageRating = $summary.data.avgRating
        PublicAuthorName = $publicReview.authorName
        PublicUserIdAbsent = "PASS"
    } | Format-List
}
finally {
    Invoke-Psql @"
DELETE FROM reviews WHERE product_id = '$productId' OR user_id IN ('$customerId', '$adminId');
DELETE FROM orders WHERE id = '$orderId';
DELETE FROM products WHERE id = '$productId';
DELETE FROM categories WHERE id = '$categoryId';
DELETE FROM brands WHERE id = '$brandId';
DELETE FROM users WHERE id IN ('$customerId', '$adminId');
"@ | Out-Null
}
