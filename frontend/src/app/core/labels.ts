import { Category, Recurrence } from './models';

const categories: Record<Category, string> = {
  HOUSING: 'Moradia', UTILITIES: 'Contas da casa', TRANSPORT: 'Transporte', FOOD: 'Alimentação',
  HEALTH: 'Saúde', EDUCATION: 'Educação', LEISURE: 'Lazer', OTHER: 'Outros',
};
const recurrences: Record<Recurrence, string> = {
  NONE: 'Não recorrente', WEEKLY: 'Semanal', MONTHLY: 'Mensal', YEARLY: 'Anual',
};
export const categoryLabel = (category: Category): string => categories[category];
export const recurrenceLabel = (recurrence: Recurrence): string => recurrences[recurrence];
