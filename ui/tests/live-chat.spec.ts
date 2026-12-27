import { expect, test } from '@playwright/test'

test('live Gemini routes typed questions to the selected order', async ({ page }) => {
  test.skip(process.env.TOMATO_VERIFY_GEMINI !== 'true', 'Requires an explicitly enabled live Gemini check')
  test.setTimeout(120_000)
  await page.goto('/app/')
  await page.getByLabel('Username').fill('demo-customer')
  await page.getByLabel('Password', { exact: true }).fill('TomatoDemo2026!')
  await page.getByRole('button', { name: 'Sign in', exact: true }).click()
  await page.getByLabel('Delivery address').fill('Janpath')
  await page.getByRole('button', { name: 'Janpath', exact: true }).click()
  await page.getByRole('button', { name: 'Save and find restaurants' }).click()
  await page.getByRole('combobox', { name: 'Restaurant' }).selectOption({ label: 'Demo Kitchen' })
  await page.getByRole('button', { name: 'Add Mango lassi' }).click()
  const creation = page.waitForResponse(r => r.url().endsWith('/api/orders') && r.request().method() === 'POST')
  await page.getByRole('button', { name: 'Place order' }).click()
  const order = await (await creation).json()
  expect(order.status).toBe('PLACED')
  const reference = '#' + order.id.slice(0, 8).toUpperCase()
  await expect(page.locator('.order-selector [aria-pressed="true"] code')).toHaveText(reference)
  await page.getByRole('button', { name: 'Ask Tomato AI' }).click()
  await expect(page.locator('.chat-head code')).toHaveText(reference)
  for (const [question, tool, phrase] of [
    ['Where is my order?', 'get_order_status', 'placed'],
    ['Why is my order late?', 'get_delay_reason', 'Payment is still pending'],
    ['What is the total on my receipt?', 'get_receipt', 'Mango lassi'],
  ]) {
    const response = page.waitForResponse(r => r.url().endsWith('/api/support/ask'))
    await page.getByLabel('Order question').fill(question)
    await page.getByRole('button', { name: 'Send message' }).click()
    const result = await response
    expect(result.request().postDataJSON().order_id).toBe(order.id)
    const current = await page.request.get('/api/orders/' + order.id, {
      headers: { authorization: await result.request().headerValue('authorization') ?? '' },
    })
    expect(await current.json()).toMatchObject({ id: order.id, status: 'PLACED' })
    const reply = await result.json()
    console.log(question, reply.mode, reply.tool)
    expect(reply).toMatchObject({ mode: 'gemini', tool, status: 'PLACED' })
    await expect(page.locator('.answer').last()).toContainText(phrase)
  }
  await expect(page.getByText('Gemini · Order records')).toHaveCount(3)
  await page.locator('.order-chat').screenshot({ path: test.info().outputPath('chat.png') })
  await page.getByRole('button', { name: 'Close chat' }).click()
  await page.getByRole('button', { name: 'Cancel order' }).click()
  await expect(page.locator('.tracking-foot')).toContainText('Cancelled')
})
