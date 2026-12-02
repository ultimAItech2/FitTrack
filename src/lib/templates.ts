import type { Day, Exercise } from './types';

interface TemplateExercise {
  name: string;
  note?: string;
  restSeconds?: number;
  bodyweight?: boolean;
}

interface TemplateDay {
  name: string;
  exercises: TemplateExercise[];
}

export interface PlanTemplate {
  name: string;
  sets: number;
  reps: string;
  days: TemplateDay[];
}

/** Longer rest for the heavy barbell lifts; everything else follows the default rest in Settings. */
const HEAVY = 120;
const PROGRESS = 'Add weight once all 3 sets reach 12';

export const FIVE_DAY_SPLIT: PlanTemplate = {
  name: '5-day split',
  sets: 3,
  reps: '8-12',
  days: [
    {
      name: 'Chest & Triceps',
      exercises: [
        { name: 'Barbell bench press', restSeconds: HEAVY },
        { name: 'Incline dumbbell press' },
        { name: 'Cable fly' },
        { name: 'Dips', bodyweight: true, note: PROGRESS },
        { name: 'Overhead cable triceps extension' },
        { name: 'Triceps pushdown' },
      ],
    },
    {
      name: 'Back & Biceps',
      exercises: [
        { name: 'Pull-up', bodyweight: true, note: PROGRESS },
        { name: 'Barbell row', restSeconds: HEAVY },
        { name: 'Lat pulldown' },
        { name: 'Seated cable row' },
        { name: 'Barbell curl' },
        { name: 'Hammer curl' },
      ],
    },
    {
      name: 'Legs & Shoulders',
      exercises: [
        { name: 'Back squat', restSeconds: HEAVY },
        { name: 'Romanian deadlift', restSeconds: HEAVY },
        { name: 'Leg press' },
        { name: 'Overhead press', restSeconds: HEAVY },
        { name: 'Lateral raise' },
        { name: 'Rear delt fly' },
      ],
    },
    {
      name: 'Upper Body',
      exercises: [
        { name: 'Dumbbell bench press' },
        { name: 'One-arm dumbbell row', note: 'Per arm' },
        { name: 'Seated dumbbell shoulder press' },
        { name: 'Neutral-grip lat pulldown' },
        { name: 'EZ-bar curl' },
        { name: 'Skull crusher' },
      ],
    },
    {
      name: 'Lower Body',
      exercises: [
        { name: 'Deadlift', restSeconds: HEAVY },
        { name: 'Bulgarian split squat', note: 'Per leg' },
        { name: 'Hip thrust' },
        { name: 'Lying leg curl' },
        { name: 'Leg extension' },
        { name: 'Standing calf raise' },
      ],
    },
  ],
};

/** The template as plan days with fresh ids, ready for the `loadPlan` action. */
export function templateDays(template: PlanTemplate, makeId: () => string): Day[] {
  return template.days.map((day) => ({
    id: makeId(),
    name: day.name,
    exercises: day.exercises.map((t) => {
      const exercise: Exercise = {
        id: makeId(),
        name: t.name,
        targetSets: template.sets,
        targetReps: template.reps,
        note: t.note ?? '',
      };
      if (t.restSeconds !== undefined) exercise.restSeconds = t.restSeconds;
      if (t.bodyweight) exercise.bodyweight = true;
      return exercise;
    }),
  }));
}
