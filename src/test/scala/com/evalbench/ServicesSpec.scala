package com.evalbench

import munit.CatsEffectSuite
import cats.effect.IO
import cats.effect.Ref
import com.evalbench.models.*
import com.evalbench.services.*
import com.evalbench.clients.MockClaudeClient

class ServicesSpec extends CatsEffectSuite {

  def makeSuiteService: IO[SuiteService] = Ref.of[IO, Map[String, Suite]](Map.empty).map(new SuiteService(_))
  def makeRubricService: IO[RubricService] = Ref.of[IO, Map[String, Rubric]](Map.empty).map(new RubricService(_))
  def makeDatasetService: IO[DatasetService] = Ref.of[IO, Map[String, Dataset]](Map.empty).map(new DatasetService(_))

  // Suite Service tests
  test("SuiteService.create creates a suite") {
    for {
      svc <- makeSuiteService
      suite <- svc.create(CreateSuiteReq("Test Suite", "A test"))
      _ = assert(suite.name == "Test Suite")
      _ = assert(suite.id.nonEmpty)
    } yield ()
  }

  test("SuiteService.get returns created suite") {
    for {
      svc <- makeSuiteService
      suite <- svc.create(CreateSuiteReq("S1", "D1"))
      found <- svc.get(suite.id)
      _ = assert(found.isDefined)
      _ = assertEquals(found.get.name, "S1")
    } yield ()
  }

  test("SuiteService.get returns None for missing") {
    for {
      svc <- makeSuiteService
      found <- svc.get("nonexistent")
      _ = assert(found.isEmpty)
    } yield ()
  }

  test("SuiteService.list returns all suites") {
    for {
      svc <- makeSuiteService
      _ <- svc.create(CreateSuiteReq("A", "d"))
      _ <- svc.create(CreateSuiteReq("B", "d"))
      all <- svc.list
      _ = assertEquals(all.size, 2)
    } yield ()
  }

  test("SuiteService.delete removes suite") {
    for {
      svc <- makeSuiteService
      suite <- svc.create(CreateSuiteReq("Del", "d"))
      deleted <- svc.delete(suite.id)
      _ = assert(deleted)
      found <- svc.get(suite.id)
      _ = assert(found.isEmpty)
    } yield ()
  }

  test("SuiteService.delete returns false for missing") {
    for {
      svc <- makeSuiteService
      deleted <- svc.delete("x")
      _ = assert(!deleted)
    } yield ()
  }

  test("SuiteService.addTask adds task to suite") {
    for {
      svc <- makeSuiteService
      suite <- svc.create(CreateSuiteReq("S", "d"))
      updated <- svc.addTask(suite.id, AddTaskReq("text-generation", "prompt", "expected"))
      _ = assert(updated.isDefined)
      _ = assertEquals(updated.get.tasks.size, 1)
    } yield ()
  }

  test("SuiteService.addTask to missing suite") {
    for {
      svc <- makeSuiteService
      result <- svc.addTask("x", AddTaskReq("t", "p", "e"))
      _ = assert(result.isEmpty)
    } yield ()
  }

  test("SuiteService.update modifies suite") {
    for {
      svc <- makeSuiteService
      suite <- svc.create(CreateSuiteReq("Old", "d"))
      updated <- svc.update(suite.id, CreateSuiteReq("New", "d2"))
      _ = assertEquals(updated.get.name, "New")
    } yield ()
  }

  test("SuiteService.count returns correct count") {
    for {
      svc <- makeSuiteService
      _ <- svc.create(CreateSuiteReq("A", "d"))
      _ <- svc.create(CreateSuiteReq("B", "d"))
      c <- svc.count
      _ = assertEquals(c, 2)
    } yield ()
  }

  // Rubric Service tests
  test("RubricService.create creates a rubric") {
    for {
      svc <- makeRubricService
      rubric <- svc.create(CreateRubricReq("R1", List(Criterion("accuracy", 0.5, "acc"), Criterion("relevance", 0.5, "rel"))))
      _ = assertEquals(rubric.name, "R1")
      _ = assertEquals(rubric.criteria.size, 2)
    } yield ()
  }

  test("RubricService.get returns rubric") {
    for {
      svc <- makeRubricService
      r <- svc.create(CreateRubricReq("R", List(Criterion("a", 1.0, "d"))))
      found <- svc.get(r.id)
      _ = assert(found.isDefined)
    } yield ()
  }

  test("RubricService.list returns all") {
    for {
      svc <- makeRubricService
      _ <- svc.create(CreateRubricReq("A", Nil))
      _ <- svc.create(CreateRubricReq("B", Nil))
      all <- svc.list
      _ = assertEquals(all.size, 2)
    } yield ()
  }

  // Evaluation Service tests
  test("EvaluationService.evaluate runs evaluation") {
    for {
      sRef <- Ref.of[IO, Map[String, Suite]](Map.empty)
      rRef <- Ref.of[IO, Map[String, Rubric]](Map.empty)
      eRef <- Ref.of[IO, Map[String, EvalRun]](Map.empty)
      ss = new SuiteService(sRef)
      rs = new RubricService(rRef)
      client = new MockClaudeClient
      es = new EvaluationService(ss, rs, client, eRef)
      suite <- ss.create(CreateSuiteReq("Test", "d"))
      _ <- ss.addTask(suite.id, AddTaskReq("text-generation", "Summarize this", "A summary"))
      rubric <- rs.create(CreateRubricReq("Basic", List(Criterion("accuracy", 0.5, "acc"), Criterion("relevance", 0.5, "rel"))))
      result <- es.evaluate(EvalRequest(suite.id, rubric.id, "claude-sonnet"))
      _ = assert(result.isDefined)
      _ = assert(result.get.results.nonEmpty)
      _ = assert(result.get.overallScore >= 0.0)
    } yield ()
  }

  test("EvaluationService.evaluate with missing suite returns None") {
    for {
      sRef <- Ref.of[IO, Map[String, Suite]](Map.empty)
      rRef <- Ref.of[IO, Map[String, Rubric]](Map.empty)
      eRef <- Ref.of[IO, Map[String, EvalRun]](Map.empty)
      ss = new SuiteService(sRef)
      rs = new RubricService(rRef)
      es = new EvaluationService(ss, rs, new MockClaudeClient, eRef)
      result <- es.evaluate(EvalRequest("x", "y", "m"))
      _ = assert(result.isEmpty)
    } yield ()
  }

  test("EvaluationService.listRuns returns runs") {
    for {
      sRef <- Ref.of[IO, Map[String, Suite]](Map.empty)
      rRef <- Ref.of[IO, Map[String, Rubric]](Map.empty)
      eRef <- Ref.of[IO, Map[String, EvalRun]](Map.empty)
      ss = new SuiteService(sRef)
      rs = new RubricService(rRef)
      es = new EvaluationService(ss, rs, new MockClaudeClient, eRef)
      suite <- ss.create(CreateSuiteReq("S", "d"))
      _ <- ss.addTask(suite.id, AddTaskReq("t", "p", "e"))
      rubric <- rs.create(CreateRubricReq("R", List(Criterion("accuracy", 1.0, "a"))))
      _ <- es.evaluate(EvalRequest(suite.id, rubric.id, "model"))
      runs <- es.listRuns
      _ = assertEquals(runs.size, 1)
    } yield ()
  }

  // Dataset Service tests
  test("DatasetService.create creates dataset") {
    for {
      svc <- makeDatasetService
      ds <- svc.create(CreateDatasetReq("Dataset1"))
      _ = assertEquals(ds.name, "Dataset1")
    } yield ()
  }

  test("DatasetService.addEntries adds entries") {
    for {
      svc <- makeDatasetService
      ds <- svc.create(CreateDatasetReq("DS"))
      entries = List(DatasetEntry("p1", "r1", List("tag1")), DatasetEntry("p2", "r2"))
      updated <- svc.addEntries(ds.id, entries)
      _ = assert(updated.isDefined)
      _ = assertEquals(updated.get.entries.size, 2)
    } yield ()
  }

  test("DatasetService.addEntries to missing dataset") {
    for {
      svc <- makeDatasetService
      result <- svc.addEntries("x", List(DatasetEntry("p", "r")))
      _ = assert(result.isEmpty)
    } yield ()
  }

  test("DatasetService.list returns all") {
    for {
      svc <- makeDatasetService
      _ <- svc.create(CreateDatasetReq("A"))
      _ <- svc.create(CreateDatasetReq("B"))
      all <- svc.list
      _ = assertEquals(all.size, 2)
    } yield ()
  }

  // Claude Client tests
  test("MockClaudeClient returns response") {
    val client = new MockClaudeClient
    client.complete("Hello", "claude").map { resp =>
      assert(resp.nonEmpty)
    }
  }

  test("MockClaudeClient custom response") {
    val client = new MockClaudeClient
    client.setResponse("hello", "Custom hello response")
    client.complete("Say hello", "claude").map { resp =>
      assertEquals(resp, "Custom hello response")
    }
  }

  test("MockClaudeClient tracks calls") {
    val client = new MockClaudeClient
    for {
      _ <- client.complete("a", "m")
      _ <- client.complete("b", "m")
      _ = assertEquals(client.getCallCount, 2)
    } yield ()
  }

  test("MockClaudeClient tokenCount") {
    val client = new MockClaudeClient
    assert(client.tokenCount("Hello world test string") > 0)
  }

  test("MockClaudeClient summarize response") {
    val client = new MockClaudeClient
    client.complete("Please summarize this text", "claude").map { resp =>
      assert(resp.toLowerCase.contains("summary"))
    }
  }

  test("MockClaudeClient code response") {
    val client = new MockClaudeClient
    client.complete("Write some code", "claude").map { resp =>
      assert(resp.contains("def") || resp.contains("solution"))
    }
  }
}
