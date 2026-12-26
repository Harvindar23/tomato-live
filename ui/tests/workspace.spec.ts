import { expect, test } from '@playwright/test'
import type { Page } from '@playwright/test'

const staffPassword = 'WorkspaceCheck2026!'

test('failed login, denied GPS and an unsupported address allow recovery', async ({ page, context }) => {
  test.setTimeout(60_000)
  await context.grantPermissions([])
  await login(page, 'demo-customer', 'wrong-password')
  await expect(page.getByRole('alert')).toBeVisible()
  await page.getByLabel('Password', { exact: true }).fill('TomatoDemo2026!')
  await page.getByRole('button', { name: 'Sign in', exact: true }).click()
  await page.getByRole('button', { name: 'Use my location' }).click()
  await expect(page.getByText(/Location unavailable/)).toBeVisible({ timeout: 15_000 })
  await page.getByLabel('Delivery address').fill('400001')
  await page.getByRole('button', { name: /400001/ }).first().click()
  await page.getByRole('button', { name: 'Save and find restaurants' }).click()
  await expect(page.getByText(/No restaurants deliver here/)).toBeVisible()
  await expect(page.getByRole('button', { name: 'Place order' })).toBeDisabled()
  await page.getByRole('button', { name: 'Change address' }).click()
  await page.getByLabel('Delivery address').fill('Janpath')
  await page.getByRole('button', { name: 'Janpath', exact: true }).click()
  await page.getByRole('button', { name: 'Save and find restaurants' }).click()
  await expect(page.getByRole('combobox', { name: 'Restaurant' })).toContainText('Demo Kitchen')
})

async function login(page: Page, username: string, password = staffPassword) {
  await page.goto('/app/')
  await page.getByLabel('Username').fill(username)
  await page.getByLabel('Password', { exact: true }).fill(password)
  await page.getByRole('button', { name: 'Sign in', exact: true }).click()
}

async function provision(admin: Page, role: 'RIDER' | 'RESTAURANT', name: string) {
  await admin.getByLabel('Role').selectOption(role)
  await admin.getByLabel('Display name').fill(name)
  await admin.getByLabel('Username').fill(name)
  await admin.getByLabel('Initial password').fill(staffPassword)
  if (role === 'RESTAURANT') {
    await admin.getByLabel('Pickup area').fill('Janpath')
    await admin.getByRole('button', { name: 'Janpath', exact: true }).click()
  }
  await admin.getByRole('button', { name: 'Create account' }).click()
  await expect(admin.getByRole('status')).toContainText('Created ' + name)
}

test('admin provisions staff, kitchen publishes a menu and a new customer cancels', async ({ page, context }) => {
  test.setTimeout(120_000)
  const suffix = Date.now().toString(36)
  const kitchen = 'kitchen-' + suffix
  const rider = 'rider-' + suffix
  await context.grantPermissions(['geolocation'])
  await context.setGeolocation({ latitude: 28.6255, longitude: 77.2191 })
  const admin = await context.newPage()
  await login(admin, process.env.TOMATO_ADMIN_USERNAME!, process.env.TOMATO_ADMIN_PASSWORD!)
  await provision(admin, 'RESTAURANT', kitchen)
  await provision(admin, 'RIDER', rider)

  const courier = await context.newPage()
  await login(courier, rider)
  await courier.getByRole('button', { name: 'Go online with GPS' }).click()
  await expect(courier.getByRole('status')).toHaveText('Online')
  await courier.getByRole('button', { name: 'Pause location' }).click()
  await expect(courier.getByRole('status')).toHaveText('Paused')
  await courier.close()

  const restaurant = await context.newPage()
  await login(restaurant, kitchen)
  await restaurant.getByLabel('Dish name').fill('Chole')
  await restaurant.getByLabel('Price in rupees').fill('149')
  await restaurant.getByRole('button', { name: 'Add dish' }).click()
  await restaurant.getByRole('button', { name: 'Edit', exact: true }).click()
  await restaurant.getByLabel('Price in rupees').fill('165')
  await restaurant.getByRole('button', { name: 'Save changes' }).click()
  await expect(restaurant.getByText('₹165 · Available')).toBeVisible()
  await restaurant.getByRole('button', { name: 'Mark sold out' }).click()
  await restaurant.getByRole('button', { name: 'Restock' }).click()
  await expect(restaurant.getByText('₹165 · Available')).toBeVisible()

  await page.goto('/app/')
  await page.getByRole('button', { name: 'Create a customer account' }).click()
  await page.getByLabel('Name', { exact: true }).fill('Flow customer')
  await page.getByLabel('Username').fill('buyer-' + suffix)
  await page.getByLabel('Password', { exact: true }).fill(staffPassword)
  await page.getByRole('button', { name: 'Create account' }).click()
  await page.getByRole('button', { name: 'Use my location' }).click()
  await page.getByRole('button', { name: 'Save and find restaurants' }).click()
  await page.getByRole('combobox', { name: 'Restaurant' }).selectOption({ label: kitchen })
  await page.getByRole('button', { name: 'Add Chole' }).click()
  await page.getByRole('button', { name: 'Place order' }).click()
  await expect(restaurant.getByText('1 × Chole')).toBeVisible()
  await expect(restaurant.getByRole('button', { name: 'Accept order' })).toHaveCount(0)
  await page.getByRole('button', { name: 'Cancel order' }).click()
  await expect(restaurant.getByText('Cancelled · ₹165.00')).toBeVisible()
  await expect(admin.getByRole('listitem').filter({ hasText: kitchen })).toContainText('Cancelled')
})

test('Bengaluru kitchen cancels a paid order and customer sees the result', async ({ page, context }) => {
  test.setTimeout(60_000)
  const restaurant = await context.newPage()
  await login(restaurant, 'demo-dosa', 'TomatoDemo2026!')
  await login(page, 'demo-customer', 'TomatoDemo2026!')
  await page.getByLabel('Delivery address').fill('Kodichikkanalli')
  await page.getByRole('button', { name: 'Kodichikkanahalli, Bengaluru' }).click()
  await page.getByRole('button', { name: 'Save and find restaurants' }).click()
  await page.getByRole('combobox', { name: 'Restaurant' }).selectOption({ label: 'Bengaluru Tiffin House' })
  await page.getByRole('button', { name: 'Add Masala dosa' }).click()
  const response = page.waitForResponse(r => r.url().endsWith('/api/orders') && r.request().method() === 'POST')
  await page.getByRole('button', { name: 'Place order' }).click()
  const order = await (await response).json()
  const reference = '#' + order.id.slice(0, 8).toUpperCase()
  await page.getByRole('button', { name: 'Simulate payment' }).click()
  const row = restaurant.getByRole('listitem').filter({ hasText: reference })
  await row.getByRole('button', { name: 'Accept order' }).click()
  await page.getByRole('button', { name: 'Why is it late?' }).click()
  await expect(page.locator('.answer')).toContainText('preparing')
  await row.getByRole('button', { name: 'Cancel order' }).click()
  await expect(page.getByRole('listitem').filter({ hasText: reference })).toContainText('Cancelled')
})
