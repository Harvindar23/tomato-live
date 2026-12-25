import { expect, test } from '@playwright/test'

test('walks a sample order through dispatch, live tracking and support', async ({ page }) => {
  const failures: string[] = []
  page.on('pageerror', error => failures.push(error.message))
  await page.goto('/demo/')
  await expect(page.getByRole('heading', { name: 'Delivery control' })).toBeVisible()
  await page.getByRole('button', { name: 'Create sample order' }).click()
  await page.getByLabel('Sandbox payment secret').fill(process.env.TOMATO_PAYMENT_WEBHOOK_SECRET ?? '')
  await page.getByRole('button', { name: 'Verify mock payment' }).click()
  await page.getByRole('button', { name: 'Accept as restaurant' }).click()
  await page.getByRole('button', { name: 'Mark food ready' }).click()
  await page.getByRole('button', { name: 'Accept rider offer' }).click({ timeout: 20_000 })
  await page.getByRole('button', { name: 'Confirm pickup' }).click()

  const rider = page.getByTestId('rider-position')
  await expect(rider).toBeVisible()
  const first = await rider.getAttribute('data-position')
  await expect(rider).not.toHaveAttribute('data-position', first!, { timeout: 12_000 })
  await expect(page.getByTestId('eta')).toHaveText(/\d+ min/)
  await page.getByRole('button', { name: 'Mark delivered' }).click()
  await expect(page.getByTestId('eta')).toHaveText('Arrived')
  await page.getByRole('button', { name: 'Where is my order?' }).click()
  await expect(page.getByText('Your order was delivered.')).toBeVisible()
  expect(failures).toEqual([])
})

test('keeps the demo readable on a narrow screen', async ({ page }) => {
  await page.setViewportSize({ width: 375, height: 812 })
  await page.goto('/demo/')
  await expect(page.getByRole('heading', { name: 'Live tracking' })).toBeVisible()
  const overflow = await page.evaluate(() => document.documentElement.scrollWidth > window.innerWidth)
  expect(overflow).toBe(false)
})
