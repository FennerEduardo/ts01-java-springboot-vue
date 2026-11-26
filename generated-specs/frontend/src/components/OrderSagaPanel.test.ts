import { beforeEach, describe, expect, it, vi } from 'vitest';
import { flushPromises, mount } from '@vue/test-utils';
import { createPinia, setActivePinia } from 'pinia';
import OrderSagaPanel from './OrderSagaPanel.vue';
import { setOrderSagaClient } from '../stores/order-saga.store';
import type { OrderSagaClient } from '../api/order-saga-client';

const emptyPage = { items: [], page: 1, size: 20, total: 0 };

describe('OrderSagaPanel', () => {
  beforeEach(() => setActivePinia(createPinia()));

  it('executes a command and lists the resulting event', async () => {
    const execute = vi.fn().mockResolvedValue({ type: 'Orderoutboxevents', aggregateId: 'agg-1', version: 1 });
    setOrderSagaClient({ execute, list: vi.fn().mockResolvedValue(emptyPage) } as unknown as OrderSagaClient);
    const wrapper = mount(OrderSagaPanel);

    await wrapper.get('[data-test="aggregate-id"]').setValue('agg-1');
    await wrapper.get('[data-test="create_order"]').trigger('click');
    await flushPromises();

    expect(wrapper.text()).toContain('Orderoutboxevents v1');
    expect(execute).toHaveBeenCalledWith('agg-1', 'create_order', expect.any(Object), expect.objectContaining({ idempotencyKey: expect.any(String) }));
  });

  it('shows the items the API reads', async () => {
    setOrderSagaClient({ list: vi.fn().mockResolvedValue({ items: [{ id: 'agg-9', state: 'PENDING', version: 2 }], page: 1, size: 20, total: 1 }) } as unknown as OrderSagaClient);
    const wrapper = mount(OrderSagaPanel);
    await flushPromises();

    expect(wrapper.get('[data-test="item-agg-9"]').text()).toContain('agg-9');
  });

  it('disables commands until an aggregate id is entered', () => {
    setOrderSagaClient({ list: vi.fn().mockResolvedValue(emptyPage) } as unknown as OrderSagaClient);
    const wrapper = mount(OrderSagaPanel);
    expect(wrapper.get('[data-test="create_order"]').attributes('disabled')).toBeDefined();
  });
});
