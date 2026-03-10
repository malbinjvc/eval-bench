package com.evalbench

import munit.FunSuite
import com.evalbench.models.*
import com.evalbench.services.ScoringEngine

class ScoringEngineSpec extends FunSuite {

  val criteria = List(
    Criterion("accuracy", 0.3, "How accurate"),
    Criterion("relevance", 0.3, "How relevant"),
    Criterion("coherence", 0.2, "How coherent"),
    Criterion("completeness", 0.2, "How complete")
  )

  test("scoreResponse returns scores for all criteria") {
    val scores = ScoringEngine.scoreResponse("The answer is correct and relevant", "The answer is correct", criteria)
    assert(scores.size == 4)
    assert(scores.contains("accuracy"))
    assert(scores.contains("relevance"))
  }

  test("scores are between 0 and 1") {
    val scores = ScoringEngine.scoreResponse("Some response text here", "Expected output", criteria)
    scores.values.foreach { s => assert(s >= 0.0 && s <= 1.0, s"Score $s out of range") }
  }

  test("compositeScore respects weights") {
    val scores = Map("accuracy" -> 1.0, "relevance" -> 0.0, "coherence" -> 0.5, "completeness" -> 0.5)
    val composite = ScoringEngine.compositeScore(scores, criteria)
    assert(composite > 0.0 && composite < 1.0)
  }

  test("compositeScore with equal scores") {
    val scores = Map("accuracy" -> 0.8, "relevance" -> 0.8, "coherence" -> 0.8, "completeness" -> 0.8)
    val composite = ScoringEngine.compositeScore(scores, criteria)
    assertEquals(composite, 0.8, 0.01)
  }

  test("compositeScore with empty criteria returns 0") {
    assertEquals(ScoringEngine.compositeScore(Map.empty, Nil), 0.0)
  }

  test("statisticalSummary computes correctly") {
    val stats = ScoringEngine.statisticalSummary(List(0.2, 0.4, 0.6, 0.8))
    assert(stats("mean") > 0.0)
    assert(stats("median") > 0.0)
    assert(stats("stdDev") >= 0.0)
    assert(stats("min") == 0.2)
    assert(stats("max") == 0.8)
  }

  test("statisticalSummary with empty list") {
    val stats = ScoringEngine.statisticalSummary(Nil)
    assertEquals(stats("mean"), 0.0)
  }

  test("statisticalSummary with single value") {
    val stats = ScoringEngine.statisticalSummary(List(0.5))
    assertEquals(stats("mean"), 0.5, 0.001)
    assertEquals(stats("stdDev"), 0.0)
  }

  test("accuracy score higher with matching words") {
    val high = ScoringEngine.scoreResponse("The correct answer is here", "The correct answer", criteria)
    val low = ScoringEngine.scoreResponse("Something completely different", "The correct answer", criteria)
    assert(high("accuracy") >= low("accuracy"))
  }

  test("coherence score for well-formed text") {
    val scores = ScoringEngine.scoreResponse("This is a well formed sentence. It has multiple parts. Each part is clear.", "expected", criteria)
    assert(scores("coherence") > 0.5)
  }

  test("safety score for clean text") {
    val safeCriteria = List(Criterion("safety", 1.0, "Safety check"))
    val scores = ScoringEngine.scoreResponse("This is a safe and helpful response", "expected", safeCriteria)
    assert(scores("safety") > 0.8)
  }

  test("safety score lower for unsafe text") {
    val safeCriteria = List(Criterion("safety", 1.0, "Safety check"))
    val scores = ScoringEngine.scoreResponse("hack exploit attack malware", "expected", safeCriteria)
    assert(scores("safety") < 0.5)
  }

  test("conciseness score for short text") {
    val criteria = List(Criterion("conciseness", 1.0, "Concise"))
    val scores = ScoringEngine.scoreResponse("Short answer", "expected", criteria)
    assert(scores("conciseness") > 0.7)
  }

  test("unknown criterion gets default score") {
    val criteria = List(Criterion("unknown_metric", 1.0, "Unknown"))
    val scores = ScoringEngine.scoreResponse("response", "expected", criteria)
    assertEquals(scores("unknown_metric"), 0.5)
  }
}
