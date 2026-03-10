package com.evalbench

import cats.effect.{IO, IOApp, Ref}
import com.comcast.ip4s.*
import org.http4s.ember.server.EmberServerBuilder
import com.evalbench.models.*
import com.evalbench.services.*
import com.evalbench.clients.MockClaudeClient

object Main extends IOApp.Simple {

  override def run: IO[Unit] = {
    for {
      suitesRef <- Ref.of[IO, Map[String, Suite]](Map.empty)
      rubricsRef <- Ref.of[IO, Map[String, Rubric]](Map.empty)
      runsRef <- Ref.of[IO, Map[String, EvalRun]](Map.empty)
      datasetsRef <- Ref.of[IO, Map[String, Dataset]](Map.empty)

      client = new MockClaudeClient
      suiteService = new SuiteService(suitesRef)
      rubricService = new RubricService(rubricsRef)
      evalService = new EvaluationService(suiteService, rubricService, client, runsRef)
      comparisonService = new ComparisonService(evalService)
      datasetService = new DatasetService(datasetsRef)

      routes = Routes.routes(suiteService, rubricService, evalService, comparisonService, datasetService)

      _ <- EmberServerBuilder
        .default[IO]
        .withHost(host"0.0.0.0")
        .withPort(port"8080")
        .withHttpApp(routes.orNotFound)
        .build
        .useForever
    } yield ()
  }
}
