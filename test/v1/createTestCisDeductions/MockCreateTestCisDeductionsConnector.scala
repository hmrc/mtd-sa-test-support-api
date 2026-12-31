/*
 * Copyright 2026 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package v1.createTestCisDeductions

import api.connectors.DownstreamOutcome
import org.scalamock.handlers.CallHandler
import org.scalamock.scalatest.MockFactory
import org.scalatest.TestSuite
import uk.gov.hmrc.http.HeaderCarrier
import v1.createTestCisDeductions.model.request.CreateTestCisDeductionsRequestData

import scala.concurrent.{ExecutionContext, Future}

trait MockCreateTestCisDeductionsConnector extends TestSuite with MockFactory {

  val mockCreateTestCisDeductionsConnector: CreateTestCisDeductionsConnector = mock[CreateTestCisDeductionsConnector]

  object MockCreateTestCisDeductionsConnector {

    def createTestCisDeductions(requestData: CreateTestCisDeductionsRequestData): CallHandler[Future[DownstreamOutcome[Unit]]] =
      (
        mockCreateTestCisDeductionsConnector
          .createTestCisDeductions(_: CreateTestCisDeductionsRequestData)(
            _: HeaderCarrier,
            _: ExecutionContext,
            _: String
          )
        )
        .expects(requestData, *, *, *)

  }

}
