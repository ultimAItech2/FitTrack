import { useState, type CSSProperties, type FormEvent } from "react";
import { Icon } from "../components/Icon";
import { RestSelect } from "../components/RestSelect";
import { SetsStepper } from "../components/SetsStepper";
import { ConfirmSheet, Sheet, useSheetDismiss } from "../components/Sheet";
import { useOpenDay } from "../lib/fold";
import { newId } from "../lib/ids";
import { FIVE_DAY_SPLIT, templateDays } from "../lib/templates";
import { useStore } from "../lib/store";
import {
  MAX_DAYS,
  MIN_DAYS,
  type AppState,
  type Day,
  type Exercise,
} from "../lib/types";

const DEFAULT_SETS = 3;

function hasHistory(state: AppState, exerciseIds: string[]): boolean {
  return Object.values(state.sessions).some((s) =>
    exerciseIds.some((id) => id in s.entries),
  );
}

interface EditorProps {
  day: Day;
  exercise: Exercise | null;
  onClose: () => void;
  onDelete: (exercise: Exercise) => void;
}

function ExerciseEditor(props: EditorProps) {
  const { day, exercise, onClose } = props;
  return (
    <Sheet
      title={exercise ? "Edit exercise" : `Add exercise to ${day.name}`}
      onClose={onClose}
    >
      <EditorForm {...props} />
    </Sheet>
  );
}

function EditorForm({ day, exercise, onDelete }: EditorProps) {
  const { state, dispatch } = useStore();
  const dismiss = useSheetDismiss();
  const [name, setName] = useState(exercise?.name ?? "");
  const [sets, setSets] = useState(exercise?.targetSets ?? DEFAULT_SETS);
  const [reps, setReps] = useState(exercise?.targetReps ?? "");
  const [note, setNote] = useState(exercise?.note ?? "");
  const [rest, setRest] = useState<number | null>(
    exercise?.restSeconds ?? null,
  );
  const [bodyweight, setBodyweight] = useState(exercise?.bodyweight === true);

  const submit = (e: FormEvent) => {
    e.preventDefault();
    const trimmed = name.trim();
    if (!trimmed) return;
    const next: Exercise = {
      id: exercise?.id ?? newId(),
      name: trimmed,
      targetSets: sets,
      targetReps: reps.trim(),
      note: note.trim(),
    };
    if (rest !== null) next.restSeconds = rest;
    if (bodyweight) next.bodyweight = true;
    dispatch(
      exercise
        ? { type: "updateExercise", dayId: day.id, exercise: next }
        : { type: "addExercise", dayId: day.id, exercise: next },
    );
    dismiss();
  };

  return (
    <form className="form" onSubmit={submit}>
      <label className="field">
        <span>Name</span>
        <input
          type="text"
          value={name}
          onChange={(e) => setName(e.target.value)}
          placeholder="e.g. Bench press"
          maxLength={60}
          autoFocus={!exercise}
          autoComplete="off"
          autoCapitalize="sentences"
          required
        />
      </label>
      <div className="field-row">
        <SetsStepper value={sets} onChange={setSets} />
        <label className="field">
          <span>Target reps (optional)</span>
          <input
            type="text"
            inputMode="text"
            value={reps}
            onChange={(e) => setReps(e.target.value)}
            placeholder="e.g. 8–12"
            maxLength={12}
            autoComplete="off"
            aria-describedby="reps-hint"
          />
        </label>
      </div>
      <p className="field-hint" id="reps-hint">
        With a target such as 8–12, the log tells you when it is time to add
        weight.
      </p>
      <label className="field">
        <span>Note (optional)</span>
        <input
          type="text"
          value={note}
          onChange={(e) => setNote(e.target.value)}
          placeholder="e.g. Incline, seat position 4"
          maxLength={120}
          autoComplete="off"
        />
      </label>
      <RestSelect
        label="Rest between sets"
        value={rest}
        onChange={setRest}
        defaultSeconds={state.settings.restSeconds}
      />
      <label className="check">
        <input
          type="checkbox"
          name="bodyweight"
          checked={bodyweight}
          onChange={(e) => setBodyweight(e.target.checked)}
        />
        <span>
          Body weight exercise, such as pull-ups or dips. Your body weight
          counts as load, and the weight you enter is what you add on top.
        </span>
      </label>
      <div className="sheet-actions">
        <button
          type="submit"
          className="btn btn-primary"
          disabled={!name.trim()}
        >
          {exercise ? "Save" : "Add exercise"}
        </button>
        {exercise && (
          <button
            type="button"
            className="btn btn-danger-quiet"
            onClick={() => onDelete(exercise)}
          >
            <Icon name="trash" size={18} />
            Delete exercise
          </button>
        )}
      </div>
    </form>
  );
}

type Dialog =
  | { kind: "edit"; dayId: string; exerciseId: string | null }
  | { kind: "deleteExercise"; dayId: string; exercise: Exercise }
  | { kind: "deleteDay"; dayId: string }
  | { kind: "template" };

export function PlanPage() {
  const { state, dispatch } = useStore();
  const [dialog, setDialog] = useState<Dialog | null>(null);
  const [alsoHistory, setAlsoHistory] = useState(false);
  const days = state.plan.days;

  const open = (next: Dialog) => {
    setAlsoHistory(false);
    setDialog(next);
  };
  const close = () => setDialog(null);
  const { openId, toggle, save, headRef } = useOpenDay();
  // A new day opens right away, ready to be named and filled.
  const addDay = () => {
    const id = newId();
    dispatch({ type: "addDay", id, name: `Day ${days.length + 1}` });
    toggle(id);
  };
  const dialogDay =
    dialog && "dayId" in dialog
      ? days.find((d) => d.id === dialog.dayId)
      : undefined;
  const loadTemplate = () =>
    dispatch({ type: "loadPlan", days: templateDays(FIVE_DAY_SPLIT, newId) });

  const historyChoice = (
    <label className="check">
      <input
        type="checkbox"
        checked={alsoHistory}
        onChange={(e) => setAlsoHistory(e.target.checked)}
      />
      <span>
        Also delete the logged history. Otherwise it stays on the Progress page.
      </span>
    </label>
  );

  return (
    <>
      <header className="page-head">
        <h1>Plan</h1>
        <p className="muted">
          {days.length === 0
            ? "Between 1 and 7 training days per week."
            : `${days.length} of ${MAX_DAYS} training days. Tap an exercise to change it.`}
        </p>
      </header>

      {days.length === 0 && (
        <section className="empty">
          <div className="empty-mark">
            <Icon name="plan" size={28} />
          </div>
          <h2>Build your week</h2>
          <p>
            Add a day for each workout you do in a week, then fill it with
            exercises.
          </p>
          <button type="button" className="btn btn-primary" onClick={addDay}>
            Add first day
          </button>
          <button type="button" className="btn" onClick={loadTemplate}>
            Use the 5-day split
          </button>
          <p className="empty-note">
            Chest &amp; triceps, back &amp; biceps, legs &amp; shoulders, upper
            body, lower body. 3 sets of 8–12 each.
          </p>
        </section>
      )}

      {days.length > 0 && (
        <div className="day-stack day-stack-plan">
          {days.map((day, dayIndex) => {
            const isOpen = openId === day.id;
            const bodyId = `plan-day-${day.id}`;
            const count = day.exercises.length;
            return (
              <section
                className={`day-fold${isOpen ? " is-open" : ""}`}
                key={day.id}
                // Position in the stack: each day sticks a little lower than the one before.
                style={{ "--i": dayIndex } as CSSProperties}
              >
                <h2 className="day-fold-head">
                  <button
                    type="button"
                    ref={headRef(day.id)}
                    className="row-card day-row"
                    aria-expanded={isOpen}
                    aria-controls={isOpen ? bodyId : undefined}
                    onClick={() => toggle(day.id)}
                  >
                    <span className="status status-open" aria-hidden="true">
                      {dayIndex + 1}
                    </span>
                    <span className="row-main">
                      <span className="row-title">
                        {day.name || `Day ${dayIndex + 1}`}
                      </span>
                      <span className="row-sub">
                        {count === 0
                          ? "No exercises yet"
                          : `${count} ${count === 1 ? "exercise" : "exercises"}`}
                      </span>
                    </span>
                    <Icon name={isOpen ? "up" : "down"} size={18} />
                  </button>
                </h2>
                {isOpen && (
                  <div className="card plan-day" id={bodyId}>
                    <div className="plan-day-head">
                      <input
                        className="day-name"
                        type="text"
                        aria-label={`Name of day ${dayIndex + 1}`}
                        value={day.name}
                        maxLength={40}
                        placeholder={`Day ${dayIndex + 1}`}
                        onChange={(e) =>
                          dispatch({
                            type: "renameDay",
                            dayId: day.id,
                            name: e.target.value,
                          })
                        }
                        onBlur={(e) => {
                          if (!e.target.value.trim())
                            dispatch({
                              type: "renameDay",
                              dayId: day.id,
                              name: `Day ${dayIndex + 1}`,
                            });
                        }}
                      />
                      <div className="plan-day-tools">
                        <button
                          type="button"
                          className="icon-btn"
                          aria-label={`Move ${day.name} up`}
                          disabled={dayIndex === 0}
                          onClick={() =>
                            dispatch({ type: "moveDay", dayId: day.id, dir: -1 })
                          }
                        >
                          <Icon name="up" />
                        </button>
                        <button
                          type="button"
                          className="icon-btn"
                          aria-label={`Move ${day.name} down`}
                          disabled={dayIndex === days.length - 1}
                          onClick={() =>
                            dispatch({ type: "moveDay", dayId: day.id, dir: 1 })
                          }
                        >
                          <Icon name="down" />
                        </button>
                        <button
                          type="button"
                          className="icon-btn"
                          aria-label={`Delete ${day.name}`}
                          disabled={days.length <= MIN_DAYS}
                          title={
                            days.length <= MIN_DAYS
                              ? "A plan needs at least one day"
                              : undefined
                          }
                          onClick={() => open({ kind: "deleteDay", dayId: day.id })}
                        >
                          <Icon name="trash" />
                        </button>
                      </div>
                    </div>

                    {day.exercises.length === 0 ? (
                      <p className="muted plan-empty">No exercises yet.</p>
                    ) : (
                      <ul className="plan-list">
                        {day.exercises.map((exercise, i) => (
                          <li key={exercise.id}>
                            <button
                              type="button"
                              className="plan-item"
                              onClick={() =>
                                open({
                                  kind: "edit",
                                  dayId: day.id,
                                  exerciseId: exercise.id,
                                })
                              }
                            >
                              <span className="row-title">{exercise.name}</span>
                              <span className="row-sub">
                                {exercise.targetSets}{" "}
                                {exercise.targetSets === 1 ? "set" : "sets"}
                                {exercise.targetReps
                                  ? ` × ${exercise.targetReps}`
                                  : ""}
                                {exercise.note ? ` · ${exercise.note}` : ""}
                              </span>
                            </button>
                            <button
                              type="button"
                              className="icon-btn"
                              aria-label={`Move ${exercise.name} up`}
                              disabled={i === 0}
                              onClick={() =>
                                dispatch({
                                  type: "moveExercise",
                                  dayId: day.id,
                                  exerciseId: exercise.id,
                                  dir: -1,
                                })
                              }
                            >
                              <Icon name="up" size={18} />
                            </button>
                            <button
                              type="button"
                              className="icon-btn"
                              aria-label={`Move ${exercise.name} down`}
                              disabled={i === day.exercises.length - 1}
                              onClick={() =>
                                dispatch({
                                  type: "moveExercise",
                                  dayId: day.id,
                                  exerciseId: exercise.id,
                                  dir: 1,
                                })
                              }
                            >
                              <Icon name="down" size={18} />
                            </button>
                          </li>
                        ))}
                      </ul>
                    )}

                    <button
                      type="button"
                      className="btn btn-quiet"
                      onClick={() =>
                        open({ kind: "edit", dayId: day.id, exerciseId: null })
                      }
                    >
                      <Icon name="plus" size={18} />
                      Add exercise
                    </button>
                    <button
                      type="button"
                      className="btn btn-primary"
                      onClick={() => save(day.id)}
                    >
                      Save
                    </button>
                  </div>
                )}
              </section>
            );
          })}
        </div>
      )}

      {days.length > 0 && (
        <button
          type="button"
          className="btn"
          onClick={addDay}
          disabled={days.length >= MAX_DAYS}
        >
          <Icon name="plus" size={18} />
          {days.length >= MAX_DAYS ? "All 7 days in use" : "Add day"}
        </button>
      )}

      {days.length > 0 && (
        <button
          type="button"
          className="btn btn-quiet"
          onClick={() => open({ kind: "template" })}
        >
          Use the 5-day split
        </button>
      )}

      {dialog?.kind === "template" && (
        <ConfirmSheet
          title="Use the 5-day split?"
          message={`Replaces your ${days.length} ${days.length === 1 ? "day" : "days"} with five days: chest & triceps, back & biceps, legs & shoulders, upper body and lower body. Every exercise is 3 sets of 8–12. Your logged workouts stay on the Progress page.`}
          confirmLabel="Replace plan"
          onClose={close}
          onConfirm={() => {
            loadTemplate();
            close();
          }}
        />
      )}

      {dialog?.kind === "edit" && dialogDay && (
        <ExerciseEditor
          day={dialogDay}
          exercise={
            dialogDay.exercises.find((e) => e.id === dialog.exerciseId) ?? null
          }
          onClose={close}
          onDelete={(exercise) =>
            open({ kind: "deleteExercise", dayId: dialogDay.id, exercise })
          }
        />
      )}

      {dialog?.kind === "deleteExercise" && (
        <ConfirmSheet
          title={`Delete ${dialog.exercise.name}?`}
          message="The exercise is removed from your plan."
          confirmLabel="Delete exercise"
          onClose={close}
          onConfirm={() => {
            dispatch({
              type: "deleteExercise",
              dayId: dialog.dayId,
              exerciseId: dialog.exercise.id,
              deleteHistory: alsoHistory,
            });
            close();
          }}
        >
          {hasHistory(state, [dialog.exercise.id]) && historyChoice}
        </ConfirmSheet>
      )}

      {dialog?.kind === "deleteDay" && dialogDay && (
        <ConfirmSheet
          title={`Delete ${dialogDay.name}?`}
          message={
            dialogDay.exercises.length === 0
              ? "The day is removed from your plan."
              : `The day and its ${dialogDay.exercises.length} ${dialogDay.exercises.length === 1 ? "exercise" : "exercises"} are removed from your plan.`
          }
          confirmLabel="Delete day"
          onClose={close}
          onConfirm={() => {
            dispatch({
              type: "deleteDay",
              dayId: dialogDay.id,
              deleteHistory: alsoHistory,
            });
            close();
          }}
        >
          {hasHistory(
            state,
            dialogDay.exercises.map((e) => e.id),
          ) && historyChoice}
        </ConfirmSheet>
      )}
    </>
  );
}
