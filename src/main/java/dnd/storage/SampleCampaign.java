package dnd.storage;

import dnd.model.*;
import dnd.npc.NpcCards;
import dnd.npc.NpcGenerator;
import dnd.rules.CardTemplates;
import dnd.rules.MonsterBuilder;

/**
 * Fills a new project with a few things to look at and change: a welcome whiteboard, a couple of characters and monsters, an
 * encounter, a quest and a session ready to run. It is for learning the app; delete any of it.
 */
public final class SampleCampaign {
    private SampleCampaign() { }

    public static void fill(ProjectStore store) {
        TreeNode root = store.project.root;
        TreeNode folder = store.createFolder(root, "Start here");

        // ---- cards
        Card hero = CardTemplates.create(CardTemplates.BLANK_PLAYER, "Sir Aldric");
        hero.notes = "A sample player character. Make your own with + Card.";
        store.createCard(folder, hero);
        Card goblin = CardTemplates.create("goblin", "Goblin");
        store.createCard(folder, goblin);
        Card wolf = CardTemplates.create("wolf", "Wolf");
        store.createCard(folder, wolf);
        Card brute = MonsterBuilder.create("Bog Brute", "2", MonsterBuilder.Role.BRUTE, "giant");
        brute.notes = "Made with Quick monster in the New card window: just a name, a challenge rating and a role.";
        store.createCard(folder, brute);
        Card npc = NpcCards.toCard(new NpcGenerator().generate(NpcGenerator.Spec.any()));
        store.createCard(folder, npc);

        // ---- an encounter
        Encounter enc = store.createEncounter(folder, "Goblin ambush");
        enc.entries.add(new Encounter.Entry(goblin.id, 4, Combatant.Side.ENEMY, true));
        enc.entries.add(new Encounter.Entry(wolf.id, 1, Combatant.Side.ENEMY, false));
        enc.notes = "Try Build for me..., Easier and Harder, or Swap on a row. The difficulty on the right follows every change.";
        store.markEncounterDirty(enc);

        // ---- a quest
        Quest quest = new Quest();
        quest.name = "The missing caravan";
        quest.giver = npc.name;
        quest.giverId = npc.id;
        quest.summary = "A merchant caravan has not arrived. The road passes through goblin country.";
        quest.reward = "100 gp and a favour";
        quest.steps.add(new Quest.Step("Ask around the inn", false));
        quest.steps.add(new Quest.Step("Follow the tracks", false));
        quest.steps.add(new Quest.Step("Find what became of the caravan", false));
        quest.related.add(enc.id);
        store.createQuest(folder, quest);

        // ---- a session ready to run
        Session session = new Session();
        session.name = "Session 1";
        session.number = 1;
        session.prep = Session.defaultPrep();
        session.clocks.add(new Session.Clock("The goblins grow bolder", 6));
        session.related.add(enc.id);
        session.related.add(quest.id);
        session.nextSteps = "Open the Run at the table tab to see the prep checklist, a clock, this session's encounter and a place for notes.";
        store.createSession(folder, session);

        // ---- a welcome whiteboard
        Board board = store.createBoard(folder, "Welcome");
        BoardObject title = new BoardObject(BoardObject.Type.TEXT);
        title.x = 60;
        title.y = 40;
        title.fontSize = 28;
        title.bold = true;
        title.text = "Welcome to Campaign Pocketbook";
        board.objects.add(title);
        BoardObject tips = new BoardObject(BoardObject.Type.TEXT);
        tips.x = 60;
        tips.y = 110;
        tips.fontSize = 16;
        tips.wrapWidth = 520;
        tips.text = "This is a whiteboard. Double-click to write; type 1. and press Enter to start a list.\n"
                + "Everything in the project tree on the left is a sample you can change or delete.\n"
                + "Press Ctrl+P to find anything or to make something new.\n"
                + "Open the Goblin ambush encounter and press Build for me...\n"
                + "Open Session 1 and click Run at the table.\n"
                + "Press F1 for the guide, a searchable book of how to do everything.";
        board.objects.add(tips);
        store.markDirty(board);
    }
}
