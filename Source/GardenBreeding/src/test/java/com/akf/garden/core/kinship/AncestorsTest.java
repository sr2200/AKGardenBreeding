package com.akf.garden.core.kinship;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** 設計書 5.2.2 の {@code ancestors}：子の先祖は、父と母と、その親（祖父母）。 */
class AncestorsTest {
	private static Ancestor plant(long id) {
		return new Ancestor(id, "tulip/red/deep/single/medium/plain/none", false);
	}

	@Test
	void wildParentsGiveOnlyParents() {
		Ancestors child = Ancestors.ofChild(plant(1), Ancestors.NONE, plant(2), Ancestors.NONE);
		assertEquals(1, child.father().plantId());
		assertEquals(2, child.mother().plantId());
		assertNull(child.fatherFather());
		assertNull(child.motherMother());
		assertEquals(2, child.known().size());
	}

	@Test
	void parentsBecomeGrandparents() {
		Ancestors a = Ancestors.ofChild(plant(1), Ancestors.NONE, plant(2), Ancestors.NONE);
		Ancestors b = Ancestors.ofChild(plant(3), Ancestors.NONE, plant(4), Ancestors.NONE);
		Ancestors grandchild = Ancestors.ofChild(plant(10), a, plant(20), b);
		assertEquals(10, grandchild.father().plantId());
		assertEquals(20, grandchild.mother().plantId());
		assertEquals(1, grandchild.fatherFather().plantId());
		assertEquals(2, grandchild.fatherMother().plantId());
		assertEquals(3, grandchild.motherFather().plantId());
		assertEquals(4, grandchild.motherMother().plantId());
		assertEquals(6, grandchild.known().size());
	}

	@Test
	void selfPollinationRepeatsTheSamePlant() {
		Ancestors parent = Ancestors.ofChild(plant(1), Ancestors.NONE, plant(2), Ancestors.NONE);
		Ancestors child = Ancestors.ofChild(plant(5), parent, plant(5), parent);
		assertEquals(child.father(), child.mother());
		assertEquals(child.fatherFather(), child.motherFather());
		assertTrue(Ancestors.NONE.isEmpty());
		assertFalse(child.isEmpty());
	}
}
